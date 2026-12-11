package com.looin.finance.data

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import com.looin.finance.core.calc.TransactionActions
import com.looin.finance.core.model.Account
import com.looin.finance.core.model.Budget
import com.looin.finance.core.model.Category
import com.looin.finance.core.model.CategoryKind
import com.looin.finance.core.model.FinanceSettings
import com.looin.finance.core.model.Transaction
import com.looin.finance.core.period.PeriodCalculator
import com.looin.finance.core.recurring.RecurrenceCalculator
import com.looin.finance.core.recurring.RecurringRule
import com.looin.finance.core.savings.GoalStatus
import com.looin.finance.core.savings.SavingsAllocation
import com.looin.finance.core.savings.SavingsCalculator
import com.looin.finance.core.savings.SavingsGoal
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.isoDayNumber
import com.looin.finance.core.period.Period
import com.looin.finance.core.validation.AccountRules
import com.looin.finance.core.model.TransactionSource
import com.looin.finance.core.limit.LimitTarget
import com.looin.finance.core.card.CardBilling
import com.looin.finance.core.limit.SpendingLimit
import com.looin.finance.core.validation.TransactionValidator
import com.looin.finance.core.validation.ValidationResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlin.time.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

/** 저장소 규칙 위반(사용자에게 그대로 보여줄 한국어 메시지). */
class FinanceException(message: String) : Exception(message)

/** 화면 계산에 필요한 전체 데이터 묶음. 계산 자체는 :core 의 계산기가 담당한다. */
data class FinanceData(
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val budgets: List<Budget> = emptyList(),
    val settings: FinanceSettings = FinanceSettings(),
    val loaded: Boolean = false,
    val rules: List<RecurringRule> = emptyList(),
    val goals: List<SavingsGoal> = emptyList(),
    val allocations: List<SavingsAllocation> = emptyList(),
    /** 예전 지출 한도(백업에서 읽은 것). 복원 후 예산으로 옮긴다. 화면에서는 쓰지 않는다. */
    val limits: List<SpendingLimit> = emptyList(),
) {
    val goalStatuses: List<GoalStatus> by lazy { SavingsCalculator.statuses(goals, allocations) }
    val accountById by lazy { accounts.associateBy { it.id } }
    val categoryById by lazy { categories.associateBy { it.id } }
    fun categoryName(id: Long?) = id?.let { categoryById[it]?.name } ?: "미분류"
    fun accountName(id: Long?) = id?.let { accountById[it]?.name } ?: "-"
}

class FinanceRepository(
    private val db: FinanceDatabase,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val today: () -> LocalDate = { Clock.System.todayIn(TimeZone.currentSystemDefault()) },
) {
    private val dao = db.dao()

    /**
     * 쓰기 트랜잭션. 블록 안의 DAO 호출은 같은 연결을 쓰고, 예외가 나면 전부 되돌린다.
     * 중첩 호출(예: 규칙 저장 → 반복 생성)은 같은 트랜잭션 안의 중첩 트랜잭션으로 처리된다.
     */
    private suspend fun <R> tx(block: suspend () -> R): R =
        db.useWriterConnection { connection -> connection.immediateTransaction { block() } }

    val data: Flow<FinanceData> = combine(
        dao.observeAccounts(),
        dao.observeCategories(),
        dao.observeTransactions(),
        dao.observeBudgets(),
        dao.observeSettings(),
    ) { a, c, t, b, s ->
        FinanceData(
            accounts = a.map { it.toModel() },
            categories = c.map { it.toModel() },
            transactions = t.map { it.toModel() },
            budgets = b.map { it.toModel() },
            settings = s?.toModel() ?: FinanceSettings(),
            loaded = true,
        )
    }.combine(dao.observeRules()) { d, r -> d.copy(rules = r.map { it.toModel() }) }
        .combine(dao.observeGoals()) { d, g -> d.copy(goals = g.map { it.toModel() }) }
        .combine(dao.observeAllocations()) { d, a -> d.copy(allocations = a.map { it.toModel() }) }

    val settings: Flow<FinanceSettings> = dao.observeSettings().map { it?.toModel() ?: FinanceSettings() }

    /** 최초 실행 시 기본 카테고리와 설정만 생성한다(샘플 거래·계좌는 만들지 않음). */
    suspend fun ensureInitialized() {
        tx {
            if (dao.settings() == null) {
                if (dao.categories().isEmpty()) dao.insertCategories(DefaultData.categories())
                dao.upsertSettings(FinanceSettings().toEntity())
            }
            // v10 이전 계좌: 묶음이 모두 "쓸 돈"으로 들어오므로, 생활비 계산 대상이 아니던 계좌는 따로 둔 돈·저축으로 맞춘다
            dao.accounts().map { it.toModel() }.filter { it.role == com.looin.finance.core.model.AccountRole.SPEND && !it.includeInAvailable }
                .forEach { dao.updateAccount(it.copy(role = com.looin.finance.core.renewal.FreshStart.guessRole(it)).toEntity()) }
        }
        generateRecurring()
        convertLegacyLimits()
    }

    suspend fun snapshot(): FinanceData = FinanceData(
        accounts = dao.accounts().map { it.toModel() },
        categories = dao.categories().map { it.toModel() },
        transactions = dao.transactions().map { it.toModel() },
        budgets = dao.budgets().map { it.toModel() },
        settings = dao.settings()?.toModel() ?: FinanceSettings(),
        loaded = true,
        rules = dao.rules().map { it.toModel() },
        goals = dao.goals().map { it.toModel() },
        allocations = dao.allocations().map { it.toModel() },
    )

    // ── 저축 목표 ─────────────────────────────────────────

    /** 목표 추가·수정. 돈을 둘 계좌는 없음(생활비 계좌에서 떼어 둠) 또는 부채가 아닌 원화 계좌. */
    suspend fun saveGoal(goal: SavingsGoal): Long = tx {
        val errors = SavingsCalculator.validate(goal).toMutableList()
        if (goal.accountId != null) {
            val acc = dao.accounts().firstOrNull { it.id == goal.accountId }
            if (acc == null || acc.type.isLiability || acc.archived) errors += "목표의 돈을 둘 계좌를 확인하세요."
        }
        if (errors.isNotEmpty()) throw FinanceException(errors.joinToString("\n"))
        val t = now()
        if (goal.id == 0L) dao.insertGoal(goal.copy(name = goal.name.trim(), createdAt = t, updatedAt = t).toEntity())
        else {
            val old = dao.goals().firstOrNull { it.id == goal.id } ?: throw FinanceException("저축 목표를 찾을 수 없습니다.")
            dao.updateGoal(goal.copy(name = goal.name.trim(), createdAt = old.createdAt, updatedAt = t).toEntity())
            goal.id
        }
    }

    /** 목표에 돈 떼어 두기(양수) / 해제(음수). 배정 기록으로 쌓인다. */
    suspend fun allocate(goalId: Long, amount: Long, date: LocalDate, memo: String): Long = tx {
        val s = snapshot()
        val status = s.goalStatuses.firstOrNull { it.goal.id == goalId } ?: throw FinanceException("저축 목표를 찾을 수 없습니다.")
        SavingsCalculator.validateAllocation(status, amount)?.let { throw FinanceException(it) }
        if (date > today()) throw FinanceException("미래 날짜로 배정할 수 없습니다.")
        dao.insertAllocation(SavingsAllocation(goalId = goalId, amount = amount, date = date, memo = memo.trim(), createdAt = now()).toEntity())
    }

    /** 보관(완료·포기)하면 배정이 풀려 사용 가능 금액에서 빼지 않는다. 기록은 남는다. */
    suspend fun setGoalArchived(goalId: Long, archived: Boolean) = tx {
        val g = dao.goals().firstOrNull { it.id == goalId }?.toModel() ?: throw FinanceException("저축 목표를 찾을 수 없습니다.")
        dao.updateGoal(g.copy(archived = archived, updatedAt = now()).toEntity())
    }

    // ── 반복 거래 ─────────────────────────────────────────

    /**
     * 반복 규칙의 예정 거래 생성 범위: 주 회계 기간 기준 "다음 기간"의 마지막 날까지.
     * 그래서 이번 기간과 다음 기간의 예상 잔고·예산 확보액에 정기 결제가 빠짐없이 들어간다.
     */
    suspend fun recurringHorizon(): LocalDate {
        val st = dao.settings()?.toModel() ?: FinanceSettings()
        val current = PeriodCalculator.periodContaining(today(), st.primaryBasis, st.paydayDay)
        return PeriodCalculator.next(current, st.paydayDay).lastDay
    }

    /** 모든 활성 규칙에 대해 아직 만들지 않은 예정 거래를 만든다. 여러 번 호출해도 중복이 생기지 않는다. 만든 개수 반환. */
    suspend fun generateRecurring(): Int = tx {
        val horizon = recurringHorizon()
        var created = 0
        for (rule in dao.rules().map { it.toModel() }) {
            val (txs, through) = RecurrenceCalculator.plan(rule, today(), horizon, now())
            if (txs.isNotEmpty()) created += dao.insertGenerated(txs.map { it.toEntity() }).count { it != -1L }
            if (through != rule.generatedThrough) dao.updateRule(rule.copy(generatedThrough = through).toEntity())
        }
        syncCardBills()
        created
    }

    /**
     * 카드 대금 예정 이체를 이용액에 맞춘다(결제일 관리를 켠 카드만).
     *  - 결제일이 오늘 이후이고 이용이 시작된 명세마다 예정 이체 하나(원천 CARD_BILL, 결제일로 구분)
     *  - 금액이 바뀌면 고치고, 0원이면 지운다. 사용자가 완료·취소한 대금은 건드리지 않는다
     *  - 결제일 관리를 끄면 아직 예정인 대금 이체를 지운다
     */
    suspend fun syncCardBills(): Unit = tx {
        val all = dao.transactions().map { it.toModel() }
        val bills = all.filter { it.source == TransactionSource.CARD_BILL }
        val cards = dao.accounts().map { it.toModel() }.filter { it.type.isLiability }
        for (card in cards) {
            val active = CardBilling.activeStatements(card, today())
            val mine = bills.filter { it.toAccountId == card.id }
            // 관리 대상이 아닌(꺼짐·결제 계좌 바뀜) 미래 예정 대금은 정리
            mine.filter { b -> b.isPlanned && b.date >= today() && active.none { it.paymentDate == b.recurringOccurrence } }
                .forEach { dao.deleteTransaction(it.id) }
            for (st in active) {
                val amount = CardBilling.amount(card, all, st)
                val existing = mine.firstOrNull { it.recurringOccurrence == st.paymentDate }
                when {
                    existing != null && !existing.isPlanned -> Unit // 완료·취소한 대금은 그대로
                    existing != null && amount == 0L -> dao.deleteTransaction(existing.id)
                    existing != null -> if (existing.amount != amount || existing.fromAccountId != card.billingAccountId)
                        dao.updateTransaction(existing.copy(amount = amount, fromAccountId = card.billingAccountId, updatedAt = now()).toEntity())
                    amount > 0 -> dao.insertTransaction(CardBilling.billTransaction(card, st, amount, now()).toEntity())
                }
            }
        }
    }

    /**
     * 자동이체 규칙의 발생분 중 발생일이 지난(오늘 포함) 예정 거래를 그 날짜·금액으로 완료한다.
     * 앱을 열 때·날짜가 바뀔 때 [generateRecurring] 다음에 부른다. 반환값: 완료한 건수.
     */
    suspend fun completeDueAutoPay(): Int = tx {
        val due = RecurrenceCalculator.dueForAutoComplete(dao.rules().map { it.toModel() }, dao.transactions().map { it.toModel() }, today(), now())
        due.forEach { dao.updateTransaction(it.toEntity()) }
        due.size
    }

    /**
     * 규칙 저장. 수정이면 오늘 이후의 "아직 처리하지 않은" 예정 발생분을 지우고 새 규칙으로 다시 만든다.
     * 이미 완료·취소한 거래와 지난 예정 거래는 그대로 둔다.
     */
    suspend fun saveRule(rule: RecurringRule): Long = tx {
        val errors = RecurrenceCalculator.validate(rule).toMutableList()
        val s = snapshot()
        val template = RecurrenceCalculator.template(rule)
        errors += TransactionValidator.validate(template, s.accounts, s.categories, emptyList(), rule.startDate).errors
        if (errors.isNotEmpty()) throw FinanceException(errors.distinct().joinToString("\n"))
        val t = now()
        val id = if (rule.id == 0L) {
            dao.insertRule(rule.copy(generatedThrough = null, createdAt = t, updatedAt = t).toEntity())
        } else {
            val old = s.rules.firstOrNull { it.id == rule.id } ?: throw FinanceException("반복 규칙을 찾을 수 없습니다.")
            dao.deletePlannedOccurrences(rule.id, today())
            dao.updateRule(rule.copy(generatedThrough = null, createdAt = old.createdAt, updatedAt = t).toEntity())
            rule.id
        }
        generateRecurring()
        id
    }

    /** 규칙 삭제. 오늘 이후의 미처리 예정 발생분도 함께 지운다(완료·취소 기록은 보존). */
    suspend fun deleteRule(id: Long) = tx {
        dao.deletePlannedOccurrences(id, today())
        dao.deleteRule(id)
    }

    // ── 계좌 ──────────────────────────────────────────────

    suspend fun saveAccount(input: Account): Long = tx {
        // 쓸 돈 = 생활비 계산 대상(원화 자산 계좌만 가능). "쓸 돈"인데 생활비 대상이 꺼져 있으면(예전 방식 호출) 종류로 묶음을 추측
        val role = if (input.role == com.looin.finance.core.model.AccountRole.SPEND && !(input.includeInAvailable && input.canSpend))
            com.looin.finance.core.renewal.FreshStart.guessRole(input) else input.role
        val account = input.copy(role = role, includeInAvailable = role == com.looin.finance.core.model.AccountRole.SPEND)
        if (account.name.isBlank()) throw FinanceException("계좌 이름을 입력하세요.")
        // 카드 결제일 관리: 부채 계좌만, 날짜 1~31, 결제 계좌는 다른 자산 계좌
        if (account.billingDay != null) {
            if (!account.type.isLiability) throw FinanceException("결제일 관리는 카드(부채) 계좌에서만 쓸 수 있습니다.")
            if (account.billingDay !in 1..31 || account.billingStartDay !in 1..31) throw FinanceException("결제일·이용 기간 시작일은 1~31 사이여야 합니다.")
            val pay = dao.accounts().firstOrNull { it.id == account.billingAccountId }
                ?: throw FinanceException("카드 대금을 낼 계좌를 고르세요.")
            if (pay.id == account.id || pay.type.isLiability) throw FinanceException("대금을 낼 계좌는 입출금 등 자산 계좌여야 합니다.")
        }
        val t = now()
        val savedId = if (account.id == 0L) {
            dao.insertAccount(account.copy(createdAt = t, updatedAt = t).toEntity())
        } else {
            val old = dao.accounts().firstOrNull { it.id == account.id }?.toModel()
                ?: throw FinanceException("계좌를 찾을 수 없습니다.")
            val txs = dao.transactions().map { it.toModel() }
            if (old.currency != account.currency && txs.any { it.touches(account.id) }) {
                throw FinanceException("거래가 있는 계좌의 통화는 바꿀 수 없습니다.")
            }
            if (!old.archived && account.archived) {
                AccountRules.canArchive(old, txs)?.let { throw FinanceException(it) }
                if (dao.rules().any { it.active && (it.fromAccountId == account.id || it.toAccountId == account.id) }) {
                    throw FinanceException("이 계좌를 쓰는 반복 거래가 있어 보관할 수 없습니다. 반복 거래를 먼저 끄거나 지우세요.")
                }
            }
            dao.updateAccount(account.copy(createdAt = old.createdAt, updatedAt = t).toEntity())
            account.id
        }
        syncCardBills()
        savedId
    }

    suspend fun setArchived(accountId: Long, archived: Boolean) {
        val acc = dao.accounts().firstOrNull { it.id == accountId }?.toModel() ?: throw FinanceException("계좌를 찾을 수 없습니다.")
        saveAccount(acc.copy(archived = archived, includeInAvailable = if (archived) false else acc.includeInAvailable))
    }

    /** 실제 잔고를 [targetBalance] 로 맞추는 조정 거래를 기록한다. 기록된 조정 거래가 곧 변경 이력이다. */
    suspend fun adjustBalance(accountId: Long, targetBalance: Long, date: LocalDate, memo: String): Transaction? =
        tx {
            val acc = dao.accounts().firstOrNull { it.id == accountId }?.toModel()
                ?: throw FinanceException("계좌를 찾을 수 없습니다.")
            if (acc.archived) throw FinanceException("보관된 계좌는 조정할 수 없습니다.")
            if (date > today()) throw FinanceException("미래 날짜로 잔고를 조정할 수 없습니다.")
            val txs = dao.transactions().map { it.toModel() }
            val adj = AccountRules.adjustment(acc, txs, targetBalance, date, memo, now()) ?: return@tx null
            val id = dao.insertTransaction(adj.toEntity())
            adj.copy(id = id)
        }

    // ── 거래 ──────────────────────────────────────────────

    suspend fun validate(tx: Transaction): ValidationResult {
        val s = snapshot()
        return TransactionValidator.validate(tx, s.accounts, s.categories, s.transactions, today())
    }

    /** 오류가 있으면 저장하지 않는다. 경고(잔액 부족 등)는 화면에서 사용자 확인을 받은 뒤 호출한다. */
    suspend fun saveTransaction(tx: Transaction): Long = tx {
        val s = snapshot()
        val result = TransactionValidator.validate(tx, s.accounts, s.categories, s.transactions, today())
        if (!result.isValid) throw FinanceException(result.errors.joinToString("\n"))
        val t = now()
        val id = if (tx.id == 0L) {
            dao.insertTransaction(tx.copy(createdAt = t, updatedAt = t).toEntity())
        } else {
            val old = dao.transaction(tx.id) ?: throw FinanceException("거래를 찾을 수 없습니다.")
            dao.updateTransaction(tx.copy(createdAt = old.createdAt, updatedAt = t).toEntity())
            tx.id
        }
        syncCardBills() // 카드 이용액이 바뀌었을 수 있다
        id
    }

    suspend fun deleteTransaction(id: Long) = tx { dao.deleteTransaction(id); syncCardBills() }

    // ── CSV ──────────────────────────────────────────────

    /** 모든 거래를 CSV 로(엑셀용 UTF-8 BOM). 보관한 계좌·카테고리 이름도 그대로 쓴다. */
    suspend fun exportCsv(): String {
        val s = snapshot()
        return com.looin.finance.core.csv.TransactionCsvExport.export(s.transactions, s::accountName, s::categoryName) { id -> id?.let { s.accountById[it]?.currency } }
    }

    /** CSV 를 읽어 새 거래·중복·오류로 나눈다(저장하지 않음). */
    suspend fun previewCsv(text: String, defaultAccountId: Long?): com.looin.finance.core.csv.ImportPreview {
        val s = snapshot()
        return com.looin.finance.core.csv.TransactionCsvImport.preview(text, s.accounts, s.categories, s.transactions, defaultAccountId, today(), now())
    }

    /**
     * 미리보기를 지금 데이터로 다시 계산해 새 거래와, 사용자가 "중복 아님"으로 확인한 줄([keepDuplicateLines])을
     * 한 트랜잭션으로 저장한다(하나라도 실패하면 전부 취소).
     * 반환값: 저장한 건수.
     */
    suspend fun importCsv(text: String, defaultAccountId: Long?, keepDuplicateLines: Set<Int> = emptySet()): Int = tx {
        val items = previewCsv(text, defaultAccountId).items.filter {
            it.status == com.looin.finance.core.csv.ImportStatus.NEW ||
                (it.status == com.looin.finance.core.csv.ImportStatus.DUPLICATE && it.line in keepDuplicateLines && it.tx != null)
        }
        val t = now()
        items.forEach { dao.insertTransaction(it.tx!!.copy(id = 0, source = TransactionSource.IMPORT, createdAt = t, updatedAt = t).toEntity()) }
        items.size
    }


    /** [rateX10000]: 외화 거래면 처리한 날의 환율(이미 적혀 있으면 null 로 두어도 됨). */
    suspend fun completeTransaction(id: Long, actualDate: LocalDate, actualAmount: Long?, rateX10000: Long? = null) {
        val tx = dao.transaction(id)?.toModel() ?: throw FinanceException("거래를 찾을 수 없습니다.")
        val done = runCatching { TransactionActions.complete(tx, actualDate, actualAmount, now()) }
            .getOrElse { throw FinanceException(it.message ?: "완료 처리할 수 없습니다.") }
        saveTransaction(if (rateX10000 != null) done.copy(rateToKrwX10000 = rateX10000) else done)
    }

    /**
     * 스크린샷에서 읽은 거래를 한꺼번에 저장한다(하나라도 오류면 전부 취소). 경고(잔액 부족 등)는 막지 않는다.
     * 예정 완료는 그 예정을 실제 날짜·금액으로 완료 처리. 반환값: 저장·완료한 건수.
     */
    suspend fun importStatement(accountId: Long, decisions: List<com.looin.finance.core.statement.StatementImport.Decision>): Int = tx {
        val acc = dao.accounts().firstOrNull { it.id == accountId }?.toModel() ?: throw FinanceException("계좌를 찾을 수 없습니다.")
        val t = now()
        var n = 0
        for (d in decisions) {
            val date = d.row.date ?: continue
            if (d.kind == com.looin.finance.core.statement.StatementImport.Kind.COMPLETE_PLANNED) {
                val planned = d.target?.let { dao.transaction(it)?.toModel() } ?: throw FinanceException("예정 거래를 찾을 수 없어요: ${d.row.name}")
                val done = runCatching { TransactionActions.complete(planned, date, d.amount, t) }
                    .getOrElse { throw FinanceException("${d.row.name}: ${it.message ?: "완료 처리할 수 없어요."}") }
                dao.updateTransaction(done.copy(updatedAt = t).toEntity()); n++
                continue
            }
            val tx = com.looin.finance.core.statement.StatementImport.build(d, acc) ?: continue
            val s = snapshot()
            val result = TransactionValidator.validate(tx, s.accounts, s.categories, s.transactions, today())
            if (!result.isValid) throw FinanceException("${d.row.name}: ${result.errors.joinToString(" ")}")
            dao.insertTransaction(tx.copy(createdAt = t, updatedAt = t).toEntity()); n++
        }
        syncCardBills()
        n
    }

    // ── 새로 시작하기(리뉴얼) ────────────────────────────────

    /**
     * 모든 데이터를 지우고 [accounts] 로 새로 시작한다(거래·예산·고정 비용·저축 목표는 지움).
     * 카테고리는 [categories] 로(비우면 기본 카테고리), 기간은 월급 기준 [paydayDay] 일.
     */
    suspend fun startFresh(accounts: List<Account>, paydayDay: Int, categories: List<com.looin.finance.core.model.Category> = emptyList()) {
        if (paydayDay !in 1..31) throw FinanceException("한 달 시작일은 1~31 사이여야 합니다.")
        tx {
            dao.clearAllocations(); dao.clearGoals(); dao.clearLimits()
            dao.clearTransactions(); dao.clearBudgets(); dao.clearRules(); dao.clearAccounts(); dao.clearCategories()
            dao.insertCategories(if (categories.isEmpty()) DefaultData.categories() else categories.map { it.copy(id = 0).toEntity() })
            val t = now()
            accounts.forEachIndexed { i, a ->
                val role = if (a.role == com.looin.finance.core.model.AccountRole.SPEND && !a.canSpend) com.looin.finance.core.model.AccountRole.ASIDE else a.role
                dao.insertAccount(a.copy(id = 0, role = role, includeInAvailable = role == com.looin.finance.core.model.AccountRole.SPEND,
                    sortOrder = i, createdAt = t, updatedAt = t).toEntity())
            }
            dao.upsertSettings(FinanceSettings(paydayDay, com.looin.finance.core.period.PeriodBasis.PAYDAY).toEntity())
        }
        generateRecurring()
    }

    // ── Claude 와 함께 고치기(변경 코드) ────────────────────

    /**
     * [ChangeCode.parse] 로 읽은 변경을 한 번에(하나라도 실패하면 모두 되돌림) 적용한다. 바꾼 개수를 돌려준다.
     * 같은 코드에서 새로 만든 계좌는 ref 로 가리킬 수 있다.
     */
    suspend fun applyChanges(ops: List<ChangeCode.Op>): Int = tx {
        val refs = mutableMapOf<String, Long>()
        fun id(r: ChangeCode.AccountRef?): Long? = when (r) {
            null -> null
            is ChangeCode.AccountRef.Id -> r.id
            is ChangeCode.AccountRef.New -> refs[r.ref] ?: throw FinanceException("새 계좌 '${r.ref}'는 먼저 만들어야 해요(account.add 를 앞에).")
        }
        suspend fun account(id: Long) = dao.accounts().firstOrNull { it.id == id }?.toModel() ?: throw FinanceException("계좌 A$id 을(를) 찾을 수 없어요.")
        ops.forEach { op ->
            when (op) {
                is ChangeCode.Op.UpdateAccount -> {
                    val a = account(op.id)
                    val role = op.role ?: a.role
                    saveAccount(a.copy(name = op.name ?: a.name, role = role, includeInAvailable = role == com.looin.finance.core.model.AccountRole.SPEND,
                        groupName = op.group ?: a.groupName, memo = op.memo ?: a.memo, openingRateX10000 = op.rate ?: a.openingRateX10000))
                }
                is ChangeCode.Op.AddAccount -> {
                    val newId = saveAccount(Account(name = op.name, type = op.type, currency = op.currency, openingBalance = op.balance,
                        includeInAvailable = op.role == com.looin.finance.core.model.AccountRole.SPEND, role = op.role, groupName = op.group,
                        sortOrder = dao.accounts().size, openingRateX10000 = op.rate))
                    op.ref?.let { refs[it] = newId }
                }
                is ChangeCode.Op.SetBalance -> adjustBalance(op.id, op.balance, op.date, op.memo)
                is ChangeCode.Op.Archive -> setArchived(op.id, true)
                is ChangeCode.Op.AddRule -> saveRule(op.rule.copy(id = 0, fromAccountId = id(op.from), toAccountId = id(op.to)))
                is ChangeCode.Op.UpdateRule -> saveRule(op.rule.copy(fromAccountId = id(op.from), toAccountId = id(op.to)))
                is ChangeCode.Op.DeleteRule -> deleteRule(op.id)
                is ChangeCode.Op.AddPlanned -> {
                    val from = id(op.from); val to = id(op.to)
                    val cur = (from ?: to)?.let { account(it).currency } ?: com.looin.finance.core.model.KRW
                    saveTransaction(Transaction(type = op.type, status = com.looin.finance.core.model.TransactionStatus.PLANNED, amount = op.amount,
                        currency = cur, date = op.date, fromAccountId = from, toAccountId = to, categoryId = op.categoryId, memo = op.memo))
                }
                is ChangeCode.Op.SetPayday -> {
                    val st = dao.settings()?.toModel() ?: FinanceSettings()
                    dao.upsertSettings(st.copy(paydayDay = op.day, primaryBasis = com.looin.finance.core.period.PeriodBasis.PAYDAY).toEntity())
                }
            }
        }
        generateRecurring()
        ops.size
    }

    // ── 외화 ──────────────────────────────────────────────

    /** 외화 계좌의 당시 환율 채우기: 초기 잔고 환율과 거래별 환율(이 계좌가 낀 거래만). 금액은 바꾸지 않는다. */
    suspend fun setRates(accountId: Long, openingRate: Long?, rates: Map<Long, Long>) = tx {
        val acc = dao.accounts().firstOrNull { it.id == accountId }?.toModel() ?: throw FinanceException("계좌를 찾을 수 없습니다.")
        if (acc.currency == com.looin.finance.core.model.KRW) throw FinanceException("원화 계좌에는 환율을 적지 않습니다.")
        if (rates.values.any { it <= 0 } || (openingRate != null && openingRate <= 0)) throw FinanceException("환율은 0보다 커야 합니다.")
        val t = now()
        if (openingRate != null && openingRate != acc.openingRateX10000) dao.updateAccount(acc.copy(openingRateX10000 = openingRate, updatedAt = t).toEntity())
        rates.forEach { (id, r) ->
            val tx = dao.transaction(id)?.toModel() ?: return@forEach
            if (!tx.touches(accountId) || tx.rateToKrwX10000 == r) return@forEach
            dao.updateTransaction(tx.copy(rateToKrwX10000 = r, updatedAt = t).toEntity())
        }
    }

    /**
     * 거래가 있는 계좌의 통화를 바꾼다: 원화 → 외화, 외화 → 원화, 외화 → 다른 외화([com.looin.finance.core.money.CurrencyConversion]).
     * 이 계좌를 쓰는 고정 비용·카드 대금 연결이 있으면 먼저 정리해야 한다.
     */
    suspend fun convertAccountCurrency(accountId: Long, newCurrency: String, amountsAsIs: Boolean, openingRate: Long?, rates: Map<Long, Long>) = tx {
        val s = snapshot()
        val acc = s.accounts.firstOrNull { it.id == accountId } ?: throw FinanceException("계좌를 찾을 수 없습니다.")
        if (dao.rules().any { it.fromAccountId == accountId || it.toAccountId == accountId }) {
            throw FinanceException("이 계좌를 쓰는 고정 비용이 있어요. 고정 비용을 지우거나 다른 계좌로 바꾼 뒤 다시 시도하세요.")
        }
        if (s.accounts.any { it.billingAccountId == accountId && it.billingDay != null }) {
            throw FinanceException("이 계좌가 카드 대금을 내는 계좌로 지정되어 있어요. 카드 계좌에서 대금 계좌를 바꾼 뒤 다시 시도하세요.")
        }
        val r = com.looin.finance.core.money.CurrencyConversion.convert(acc, newCurrency, amountsAsIs, openingRate, rates, s.transactions, s.accountById)
        if (r.errors.isNotEmpty()) throw FinanceException(r.errors.joinToString("\n"))
        val t = now()
        dao.updateAccount(r.account.copy(updatedAt = t).toEntity())
        r.transactions.forEach { dao.updateTransaction(it.copy(updatedAt = t).toEntity()) }
        syncCardBills()
    }

    suspend fun cancelTransaction(id: Long) {
        val tx = dao.transaction(id)?.toModel() ?: throw FinanceException("거래를 찾을 수 없습니다.")
        dao.updateTransaction(TransactionActions.cancel(tx, now()).toEntity())
        syncCardBills()
    }

    suspend fun reopenTransaction(id: Long) {
        val tx = dao.transaction(id)?.toModel() ?: throw FinanceException("거래를 찾을 수 없습니다.")
        saveTransaction(TransactionActions.reopen(tx, now()))
    }

    // ── 예산 ──────────────────────────────────────────────

    suspend fun saveBudget(budget: Budget): Long = tx {
        if (budget.amount < 0) throw FinanceException("예산은 0원 이상이어야 합니다.")
        if (budget.warnPercent !in 1..99) throw FinanceException("경고 시점은 1~99% 사이여야 합니다.")
        if (budget.categoryId != null && budget.accountId != null) throw FinanceException("예산은 카테고리와 계좌 중 하나만 정할 수 있습니다.")
        if (budget.accountId != null && dao.accounts().none { it.id == budget.accountId }) throw FinanceException("계좌를 찾을 수 없습니다.")
        val duplicate = dao.budgets().any {
            it.id != budget.id && it.basis == budget.basis && it.periodStart == budget.periodStart &&
                it.categoryId == budget.categoryId && it.accountId == budget.accountId
        }
        if (duplicate) throw FinanceException("이 기간에 같은 항목의 예산이 이미 있습니다.")
        if (budget.categoryId != null) {
            val cat = dao.categories().firstOrNull { it.id == budget.categoryId }
            if (cat == null || cat.kind != CategoryKind.EXPENSE) throw FinanceException("지출 카테고리만 예산을 설정할 수 있습니다.")
        }
        if (budget.id == 0L) dao.insertBudget(budget.toEntity()) else {
            dao.updateBudget(budget.toEntity()); budget.id
        }
    }

    suspend fun deleteBudget(id: Long) = dao.deleteBudget(id)

    /** 이전 기간 예산을 대상 기간으로 복사(이미 있는 항목은 건너뜀). 복사된 개수 반환. */
    suspend fun copyBudgets(from: Period, to: Period): Int = tx {
        val all = dao.budgets().map { it.toModel() }
        val existing = all.filter { it.basis == to.basis && it.periodStart == to.start }.map { it.categoryId to it.accountId }.toSet()
        val source = all.filter { it.basis == from.basis && it.periodStart == from.start && (it.categoryId to it.accountId) !in existing }
        source.forEach {
            dao.insertBudget(it.copy(id = 0, basis = to.basis, periodStart = to.start, periodEndExclusive = to.endExclusive).toEntity())
        }
        source.size
    }

    // ── 카테고리·설정 ─────────────────────────────────────

    /**
     * 카테고리 추가·수정. 같은 종류 안에서 이름 중복 금지, 거래·예산·반복 규칙에 쓰인 카테고리는 수입↔지출 변경 금지.
     * 삭제 대신 보관(archived)을 쓴다: 지난 거래·예산 기록이 카테고리를 계속 가리킬 수 있게.
     */
    suspend fun saveCategory(category: Category): Long = tx {
        val name = category.name.trim()
        if (name.isBlank()) throw FinanceException("카테고리 이름을 입력하세요.")
        if (name.length > 20) throw FinanceException("카테고리 이름은 20자 이내로 입력하세요.")
        val all = dao.categories().map { it.toModel() }
        if (all.any { it.id != category.id && it.kind == category.kind && it.name == name }) {
            throw FinanceException("같은 이름의 ${category.kind.label} 카테고리가 이미 있습니다.")
        }
        if (category.id == 0L) {
            dao.upsertCategory(category.copy(name = name, sortOrder = all.count { it.kind == category.kind }).toEntity())
        } else {
            val old = all.firstOrNull { it.id == category.id } ?: throw FinanceException("카테고리를 찾을 수 없습니다.")
            if (old.kind != category.kind) {
                val used = dao.transactions().any { it.categoryId == category.id } || dao.budgets().any { it.categoryId == category.id } ||
                    dao.rules().any { it.categoryId == category.id }
                if (used) throw FinanceException("거래·예산에 쓰인 카테고리는 수입/지출 종류를 바꿀 수 없습니다.")
            }
            dao.upsertCategory(category.copy(name = name).toEntity())
            category.id
        }
    }

    /** 카테고리를 지우면 무엇이 바뀌는지(삭제 확인 안내용). */
    data class CategoryUsage(val transactions: Int, val budgets: Int, val rules: Int)

    suspend fun categoryUsage(id: Long) = CategoryUsage(
        dao.transactions().count { it.categoryId == id }, dao.budgets().count { it.categoryId == id }, dao.rules().count { it.categoryId == id },
    )

    /**
     * 카테고리 완전 삭제. 이 카테고리를 쓰던 거래·반복 거래는 '미분류'로 남고(금액·잔고는 그대로),
     * 이 카테고리 전용 예산은 함께 삭제된다. 한 트랜잭션으로 처리.
     */
    suspend fun deleteCategory(id: Long): CategoryUsage = tx {
        if (dao.categories().none { it.id == id }) throw FinanceException("카테고리를 찾을 수 없습니다.")
        val u = CategoryUsage(dao.uncategorizeTransactions(id), dao.deleteCategoryBudgets(id), dao.uncategorizeRules(id))
        dao.deleteCategoryLimits(id) // 이 카테고리 한도도 함께 삭제
        dao.deleteCategory(id)
        u
    }

    // ── 예전 지출 한도 → 예산 ──────────────────────────────

    /**
     * 예전 "지출 한도"(v5)를 이번 주 기간 예산으로 옮긴다(사용자 결정 2026-11-15: 한도는 예산에 합친다).
     * 같은 범위의 예산이 이미 있으면 금액은 두고 경고 비율만 가져온다. 옮긴 뒤 한도 행은 지운다.
     */
    suspend fun convertLegacyLimits(): Int = tx {
        val limits = dao.limits().map { it.toModel() }
        if (limits.isEmpty()) return@tx 0
        val st = dao.settings()?.toModel() ?: FinanceSettings()
        val p = PeriodCalculator.periodContaining(today(), st.primaryBasis, st.paydayDay)
        val budgets = dao.budgets().map { it.toModel() }.filter { it.basis == p.basis && it.periodStart == p.start }
        val accounts = dao.accounts().map { it.id }.toSet()
        val categories = dao.categories().map { it.id }.toSet()
        var n = 0
        limits.filter { it.active }.forEach { l ->
            val cat = if (l.target == LimitTarget.CATEGORY) l.targetId else null
            val acc = if (l.target == LimitTarget.ACCOUNT) l.targetId else null
            if ((cat != null && cat !in categories) || (acc != null && acc !in accounts)) return@forEach
            val same = budgets.firstOrNull { it.categoryId == cat && it.accountId == acc }
            if (same != null) dao.updateBudget(same.copy(warnPercent = l.warnPercent).toEntity())
            else dao.insertBudget(Budget(basis = p.basis, periodStart = p.start, periodEndExclusive = p.endExclusive,
                categoryId = cat, amount = l.amount, accountId = acc, warnPercent = l.warnPercent).toEntity())
            n++
        }
        dao.clearLimits()
        n
    }

    /** 기간 설정을 바꿔도 거래·예산 기록은 그대로 둔다(예산은 생성 당시 기간을 저장하고 있음). */
    suspend fun updateSettings(settings: FinanceSettings) {
        if (settings.paydayDay !in 1..31) throw FinanceException("급여 기준일은 1~31 사이여야 합니다.")
        dao.upsertSettings(settings.toEntity())
        generateRecurring() // 기간 기준이 바뀌면 반복 거래 생성 범위도 바뀐다
    }

    // ── 백업·복원 ─────────────────────────────────────────

    suspend fun exportBackup(appVersion: String): String = BackupCodec.encode(snapshot(), now(), appVersion)

    /**
     * 백업 파일로 현재 데이터를 모두 바꾼다. 파일을 먼저 끝까지 검증하고, 교체는 한 트랜잭션으로 처리해
     * 중간에 실패하면 기존 데이터가 그대로 남는다. 복원 후 요약값을 다시 비교한다.
     */
    suspend fun restoreBackup(text: String): BackupCodec.Summary {
        val incoming = BackupCodec.decode(text)
        tx {
            dao.clearAllocations(); dao.clearGoals(); dao.clearLimits()
            dao.clearTransactions(); dao.clearBudgets(); dao.clearRules(); dao.clearAccounts(); dao.clearCategories()
            dao.insertCategories(incoming.categories.map { it.toEntity() })
            dao.insertAccounts(incoming.accounts.map { it.toEntity() })
            dao.insertTransactions(incoming.transactions.map { it.toEntity() })
            dao.insertBudgets(incoming.budgets.map { it.toEntity() })
            dao.insertRules(incoming.rules.map { it.toEntity() })
            dao.insertGoals(incoming.goals.map { it.toEntity() })
            dao.insertAllocations(incoming.allocations.map { it.toEntity() })
            dao.insertLimits(incoming.limits.map { it.toEntity() }) // 예전 백업의 한도 → 아래에서 예산으로 옮김
            dao.upsertSettings(incoming.settings.toEntity())
            val after = BackupCodec.summarize(snapshot())
            if (after != BackupCodec.summarize(incoming)) throw FinanceException("복원 결과가 백업과 일치하지 않아 취소했습니다.")
        }
        generateRecurring()
        convertLegacyLimits() // 예전 백업의 지출 한도 → 이번 기간 예산
        return BackupCodec.summarize(incoming)
    }

    fun today(): LocalDate = today.invoke()
}

object DefaultData {
    private val expense = listOf(
        "식비" to 0xFFE57373, "카페·간식" to 0xFFFFB74D, "교통" to 0xFF64B5F6, "주거·관리비" to 0xFF9575CD,
        "통신" to 0xFF4DB6AC, "생활용품" to 0xFFA1887F, "의료·건강" to 0xFFF06292, "문화·여가" to 0xFF81C784,
        "쇼핑" to 0xFFBA68C8, "교육" to 0xFF7986CB, "경조사" to 0xFFFF8A65, "보험" to 0xFF90A4AE, "기타 지출" to 0xFFBDBDBD,
    )
    private val income = listOf(
        "급여" to 0xFF1E88E5, "부수입" to 0xFF43A047, "용돈" to 0xFF00ACC1, "이자·배당" to 0xFF5E35B1, "기타 수입" to 0xFF757575,
    )

    fun categories(): List<CategoryEntity> =
        expense.mapIndexed { i, (n, c) -> CategoryEntity(name = n, kind = CategoryKind.EXPENSE, colorArgb = c, sortOrder = i, archived = false) } +
            income.mapIndexed { i, (n, c) -> CategoryEntity(name = n, kind = CategoryKind.INCOME, colorArgb = c, sortOrder = i, archived = false) }
}

// ── 매퍼 ─────────────────────────────────────────────────

fun AccountEntity.toModel() = Account(id, name, type, currency, openingBalance, includeInAvailable, archived, memo, sortOrder, rateToKrwX10000, createdAt, updatedAt, colorArgb, billingDay, billingStartDay, billingAccountId, openingRateX10000, role, groupName)
fun Account.toEntity() = AccountEntity(id, name.trim(), type, currency, openingBalance, includeInAvailable, archived, memo, sortOrder, rateToKrwX10000, createdAt, updatedAt, colorArgb, billingDay, billingStartDay, billingAccountId, openingRateX10000, role, groupName.trim())
fun CategoryEntity.toModel() = Category(id, name, kind, colorArgb, sortOrder, archived)
fun Category.toEntity() = CategoryEntity(id, name.trim(), kind, colorArgb, sortOrder, archived)
fun TransactionEntity.toModel() = Transaction(id, type, status, amount, currency, date, completedDate, fromAccountId, toAccountId, categoryId, memo, source, linkedPlannedId, toAmount, createdAt, updatedAt, recurringId, recurringOccurrence, attachment, rateToKrwX10000)
fun Transaction.toEntity() = TransactionEntity(id, type, status, amount, currency, date, completedDate, fromAccountId, toAccountId, categoryId, memo, source, linkedPlannedId, toAmount, createdAt, updatedAt, recurringId, recurringOccurrence, attachment, rateToKrwX10000)
fun SavingsGoalEntity.toModel() = SavingsGoal(id, name, targetAmount, targetDate, accountId, colorArgb, archived, memo, createdAt, updatedAt)
fun SavingsGoal.toEntity() = SavingsGoalEntity(id, name, targetAmount, targetDate, accountId, colorArgb, archived, memo, createdAt, updatedAt)
fun SavingsAllocationEntity.toModel() = SavingsAllocation(id, goalId, amount, date, memo, createdAt)
fun SavingsAllocation.toEntity() = SavingsAllocationEntity(id, goalId, amount, date, memo, createdAt)
fun RecurringRuleEntity.toModel() = RecurringRule(
    id, name, type, amount, currency, fromAccountId, toAccountId, categoryId, frequency, interval, dayOfMonth,
    dayOfWeek?.let { n -> DayOfWeek.entries.first { it.isoDayNumber == n } }, startDate, endDate, active, generatedThrough, memo, createdAt, updatedAt,
    autoComplete,
)
fun RecurringRule.toEntity() = RecurringRuleEntity(
    id, name.trim(), type, amount, currency, fromAccountId, toAccountId, categoryId, frequency, interval, dayOfMonth,
    dayOfWeek?.isoDayNumber, startDate, endDate, active, generatedThrough, memo, createdAt, updatedAt, autoComplete,
)
fun SpendingLimitEntity.toModel() = SpendingLimit(id, target, targetId, amount, warnPercent, active, createdAt, updatedAt)
fun SpendingLimit.toEntity() = SpendingLimitEntity(id, target, targetId, amount, warnPercent, active, createdAt, updatedAt)
fun BudgetEntity.toModel() = Budget(id, basis, periodStart, periodEndExclusive, categoryId, amount, memo, accountId, warnPercent)
fun Budget.toEntity() = BudgetEntity(id, basis, periodStart, periodEndExclusive, categoryId, amount, memo, accountId, warnPercent)
fun SettingsEntity.toModel() = FinanceSettings(paydayDay, primaryBasis)
fun FinanceSettings.toEntity() = SettingsEntity(1, paydayDay, primaryBasis)
