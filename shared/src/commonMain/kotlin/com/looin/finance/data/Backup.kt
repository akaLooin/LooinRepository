package com.looin.finance.data

import com.looin.finance.core.model.Account
import com.looin.finance.core.model.AccountType
import com.looin.finance.core.model.Budget
import com.looin.finance.core.model.Category
import com.looin.finance.core.model.CategoryKind
import com.looin.finance.core.model.FinanceSettings
import com.looin.finance.core.model.Transaction
import com.looin.finance.core.model.TransactionSource
import com.looin.finance.core.model.TransactionStatus
import com.looin.finance.core.model.TransactionType
import com.looin.finance.core.period.PeriodBasis
import com.looin.finance.core.recurring.Frequency
import com.looin.finance.core.recurring.RecurringRule
import com.looin.finance.core.limit.LimitTarget
import com.looin.finance.core.limit.SpendingLimit
import com.looin.finance.core.savings.SavingsAllocation
import com.looin.finance.core.savings.SavingsGoal
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put

/**
 * 백업 파일(JSON) 형식. Android·PC·iOS 공용(kotlinx.serialization).
 *
 * - 금액은 최소 통화 단위 정수, 날짜는 "YYYY-MM-DD" 문자열
 * - [summary]에 건수와 금액 합계를 함께 저장하고, 복원 전에 다시 계산해 일치하는지 검사한다(파일 손상·편집 감지)
 * - 형식이 바뀌면 [FORMAT_VERSION]을 올리고 이전 버전 읽기를 유지한다
 * - 값이 없는(null) 항목은 키를 생략한다. 1.0.0(Android, org.json) 시절 파일과 같은 모양이며 서로 읽을 수 있다.
 */
object BackupCodec {
    const val FORMAT = "looin-finance-backup"
    /** 2: 저축 목표·배정 기록 추가(1.0.0 이후). 버전 1 파일도 읽는다(목표 없음으로). */
    const val FORMAT_VERSION = 2

    private val json = Json { prettyPrint = true }

    data class Summary(
        val accounts: Int, val categories: Int, val transactions: Int, val budgets: Int, val rules: Int,
        val transactionAmountSum: Long, val openingBalanceSum: Long,
        val goals: Int = 0, val allocations: Int = 0, val allocationAmountSum: Long = 0,
    )

    fun summarize(d: FinanceData) = Summary(
        d.accounts.size, d.categories.size, d.transactions.size, d.budgets.size, d.rules.size,
        d.transactions.sumOf { it.amount }, d.accounts.sumOf { it.openingBalance },
        d.goals.size, d.allocations.size, d.allocations.sumOf { it.amount },
    )

    private fun JsonObjectBuilder.putOpt(key: String, value: Long?) { if (value != null) put(key, value) }
    private fun JsonObjectBuilder.putOpt(key: String, value: Int?) { if (value != null) put(key, value) }
    private fun JsonObjectBuilder.putOpt(key: String, value: String?) { if (value != null) put(key, value) }

    fun encode(d: FinanceData, exportedAtMillis: Long, appVersion: String): String {
        val s = summarize(d)
        val root = buildJsonObject {
            put("format", FORMAT)
            put("formatVersion", FORMAT_VERSION)
            put("appVersion", appVersion)
            put("exportedAt", exportedAtMillis)
            put("settings", buildJsonObject {
                put("paydayDay", d.settings.paydayDay); put("primaryBasis", d.settings.primaryBasis.name)
            })
            put("accounts", buildJsonArray {
                d.accounts.forEach { a ->
                    add(buildJsonObject {
                        put("id", a.id); put("name", a.name); put("type", a.type.name); put("currency", a.currency)
                        put("openingBalance", a.openingBalance); put("includeInAvailable", a.includeInAvailable); put("archived", a.archived)
                        put("memo", a.memo); put("sortOrder", a.sortOrder); putOpt("rateToKrwX10000", a.rateToKrwX10000)
                        put("createdAt", a.createdAt); put("updatedAt", a.updatedAt)
                        if (a.colorArgb != 0L) put("colorArgb", a.colorArgb) // 앱 v7~, 없으면 기본 색
                        // 앱 v8~: 카드 결제일 관리(없으면 꺼짐)
                        putOpt("billingDay", a.billingDay); put("billingStartDay", a.billingStartDay); putOpt("billingAccountId", a.billingAccountId); putOpt("openingRateX10000", a.openingRateX10000)
                        put("role", a.role.name); put("groupName", a.groupName)
                    })
                }
            })
            put("categories", buildJsonArray {
                d.categories.forEach { c ->
                    add(buildJsonObject {
                        put("id", c.id); put("name", c.name); put("kind", c.kind.name); put("colorArgb", c.colorArgb)
                        put("sortOrder", c.sortOrder); put("archived", c.archived)
                    })
                }
            })
            put("transactions", buildJsonArray {
                d.transactions.forEach { t ->
                    add(buildJsonObject {
                        put("id", t.id); put("type", t.type.name); put("status", t.status.name); put("amount", t.amount)
                        put("currency", t.currency); put("date", t.date.toString()); putOpt("completedDate", t.completedDate?.toString())
                        putOpt("fromAccountId", t.fromAccountId); putOpt("toAccountId", t.toAccountId); putOpt("categoryId", t.categoryId)
                        put("memo", t.memo); put("source", t.source.name); putOpt("linkedPlannedId", t.linkedPlannedId); putOpt("toAmount", t.toAmount)
                        put("createdAt", t.createdAt); put("updatedAt", t.updatedAt)
                        putOpt("recurringId", t.recurringId); putOpt("recurringOccurrence", t.recurringOccurrence?.toString())
                        putOpt("rateToKrwX10000", t.rateToKrwX10000)
                    })
                }
            })
            put("budgets", buildJsonArray {
                d.budgets.forEach { b ->
                    add(buildJsonObject {
                        put("id", b.id); put("basis", b.basis.name); put("periodStart", b.periodStart.toString())
                        put("periodEndExclusive", b.periodEndExclusive.toString()); putOpt("categoryId", b.categoryId)
                        put("amount", b.amount); put("memo", b.memo)
                        // 앱 v6~: 계좌 예산·경고 비율(없으면 카테고리/전체, 80%)
                        putOpt("accountId", b.accountId); put("warnPercent", b.warnPercent)
                    })
                }
            })
            put("recurringRules", buildJsonArray {
                d.rules.forEach { r ->
                    add(buildJsonObject {
                        put("id", r.id); put("name", r.name); put("type", r.type.name); put("amount", r.amount); put("currency", r.currency)
                        putOpt("fromAccountId", r.fromAccountId); putOpt("toAccountId", r.toAccountId); putOpt("categoryId", r.categoryId)
                        put("frequency", r.frequency.name); put("interval", r.interval); putOpt("dayOfMonth", r.dayOfMonth)
                        putOpt("dayOfWeek", r.dayOfWeek?.isoDayNumber); put("startDate", r.startDate.toString())
                        putOpt("endDate", r.endDate?.toString()); put("active", r.active); putOpt("generatedThrough", r.generatedThrough?.toString())
                        put("memo", r.memo); put("createdAt", r.createdAt); put("updatedAt", r.updatedAt)
                        if (r.autoComplete) put("autoComplete", true) // 없으면 꺼짐(형식 2 그대로, 옛 앱도 읽을 수 있음)
                    })
                }
            })
            put("savingsGoals", buildJsonArray {
                d.goals.forEach { g ->
                    add(buildJsonObject {
                        put("id", g.id); put("name", g.name); put("targetAmount", g.targetAmount); putOpt("targetDate", g.targetDate?.toString())
                        putOpt("accountId", g.accountId); put("colorArgb", g.colorArgb); put("archived", g.archived); put("memo", g.memo)
                        put("createdAt", g.createdAt); put("updatedAt", g.updatedAt)
                    })
                }
            })
            put("savingsAllocations", buildJsonArray {
                d.allocations.forEach { a ->
                    add(buildJsonObject {
                        put("id", a.id); put("goalId", a.goalId); put("amount", a.amount); put("date", a.date.toString())
                        put("memo", a.memo); put("createdAt", a.createdAt)
                    })
                }
            })
            put("summary", buildJsonObject {
                put("accounts", s.accounts); put("categories", s.categories); put("transactions", s.transactions)
                put("budgets", s.budgets); put("recurringRules", s.rules); put("transactionAmountSum", s.transactionAmountSum)
                put("openingBalanceSum", s.openingBalanceSum)
                put("savingsGoals", s.goals); put("savingsAllocations", s.allocations); put("allocationAmountSum", s.allocationAmountSum)
            })
        }
        return json.encodeToString(JsonObject.serializer(), root)
    }

    /** 파일 내용을 해석하고 검증한다. 문제가 있으면 [FinanceException](한국어 이유). */
    fun decode(text: String): FinanceData {
        val root = try { json.parseToJsonElement(text).jsonObject } catch (e: Exception) {
            throw FinanceException("백업 파일을 읽을 수 없습니다(JSON 형식 아님).")
        }
        if (root.str("format") != FORMAT) throw FinanceException("페즈뱅크(이 앱) 백업 파일이 아닙니다.")
        val version = root.intOrNull("formatVersion") ?: -1
        if (version < 1 || version > FORMAT_VERSION) throw FinanceException("지원하지 않는 백업 형식 버전입니다($version). 앱을 업데이트하세요.")
        val data = try { parse(root) } catch (e: FinanceException) { throw e } catch (e: Exception) {
            throw FinanceException("백업 파일 내용이 올바르지 않습니다: ${e.message}")
        }
        verify(data, root.obj("summary"))
        return data
    }

    private fun parse(root: JsonObject): FinanceData {
        val st = root.obj("settings")
        val settings = FinanceSettings(st.int("paydayDay"), PeriodBasis.valueOf(st.req("primaryBasis")))
        val accounts = root.arr("accounts").map { o ->
            Account(o.long("id"), o.req("name"), AccountType.valueOf(o.req("type")), o.req("currency"),
                o.long("openingBalance"), o.bool("includeInAvailable"), o.bool("archived"), o.str("memo") ?: "",
                o.intOrNull("sortOrder") ?: 0, o.longOrNull("rateToKrwX10000"), o.longOrNull("createdAt") ?: 0, o.longOrNull("updatedAt") ?: 0,
                o.longOrNull("colorArgb") ?: 0, o.intOrNull("billingDay"), o.intOrNull("billingStartDay") ?: 1, o.longOrNull("billingAccountId"), o.longOrNull("openingRateX10000"),
                // 묶음이 없는 예전 백업: 생활비 계산 대상 = 쓸 돈, 저축 계좌 = 저축, 나머지 = 따로 둔 돈
                role = o.str("role")?.let { r -> com.looin.finance.core.model.AccountRole.entries.firstOrNull { it.name == r } }
                    ?: if (o.bool("includeInAvailable")) com.looin.finance.core.model.AccountRole.SPEND
                    else if (o.str("type") == "SAVINGS") com.looin.finance.core.model.AccountRole.SAVINGS else com.looin.finance.core.model.AccountRole.ASIDE,
                groupName = o.str("groupName") ?: "")
        }
        val categories = root.arr("categories").map { o ->
            Category(o.long("id"), o.req("name"), CategoryKind.valueOf(o.req("kind")), o.long("colorArgb"),
                o.intOrNull("sortOrder") ?: 0, o.boolOrNull("archived") ?: false)
        }
        val transactions = root.arr("transactions").map { o ->
            Transaction(
                id = o.long("id"), type = TransactionType.valueOf(o.req("type")), status = TransactionStatus.valueOf(o.req("status")),
                amount = o.long("amount"), currency = o.req("currency"), date = LocalDate.parse(o.req("date")),
                completedDate = o.str("completedDate")?.let(LocalDate::parse),
                fromAccountId = o.longOrNull("fromAccountId"), toAccountId = o.longOrNull("toAccountId"), categoryId = o.longOrNull("categoryId"),
                memo = o.str("memo") ?: "", source = TransactionSource.valueOf(o.req("source")),
                linkedPlannedId = o.longOrNull("linkedPlannedId"), toAmount = o.longOrNull("toAmount"),
                createdAt = o.longOrNull("createdAt") ?: 0, updatedAt = o.longOrNull("updatedAt") ?: 0,
                recurringId = o.longOrNull("recurringId"), recurringOccurrence = o.str("recurringOccurrence")?.let(LocalDate::parse),
                rateToKrwX10000 = o.longOrNull("rateToKrwX10000"),
            )
        }
        val budgets = root.arr("budgets").map { o ->
            Budget(o.long("id"), PeriodBasis.valueOf(o.req("basis")), LocalDate.parse(o.req("periodStart")),
                LocalDate.parse(o.req("periodEndExclusive")), o.longOrNull("categoryId"), o.long("amount"), o.str("memo") ?: "",
                o.longOrNull("accountId"), o.intOrNull("warnPercent") ?: 80)
        }
        val rules = (root["recurringRules"] as? JsonArray)?.map { it.jsonObject }?.map { o ->
            RecurringRule(
                id = o.long("id"), name = o.req("name"), type = TransactionType.valueOf(o.req("type")),
                amount = o.long("amount"), currency = o.req("currency"),
                fromAccountId = o.longOrNull("fromAccountId"), toAccountId = o.longOrNull("toAccountId"), categoryId = o.longOrNull("categoryId"),
                frequency = Frequency.valueOf(o.req("frequency")), interval = o.int("interval"),
                dayOfMonth = o.intOrNull("dayOfMonth"),
                dayOfWeek = o.intOrNull("dayOfWeek")?.let { n -> DayOfWeek.entries.first { it.isoDayNumber == n } },
                startDate = LocalDate.parse(o.req("startDate")), endDate = o.str("endDate")?.let(LocalDate::parse),
                active = o.bool("active"), generatedThrough = o.str("generatedThrough")?.let(LocalDate::parse),
                memo = o.str("memo") ?: "", createdAt = o.longOrNull("createdAt") ?: 0, updatedAt = o.longOrNull("updatedAt") ?: 0,
                autoComplete = o.boolOrNull("autoComplete") ?: false,
            )
        } ?: emptyList()
        val goals = (root["savingsGoals"] as? JsonArray)?.map { it.jsonObject }?.map { o ->
            SavingsGoal(o.long("id"), o.req("name"), o.long("targetAmount"), o.str("targetDate")?.let(LocalDate::parse),
                o.longOrNull("accountId"), o.long("colorArgb"), o.bool("archived"), o.str("memo") ?: "",
                o.longOrNull("createdAt") ?: 0, o.longOrNull("updatedAt") ?: 0)
        } ?: emptyList()
        val allocations = (root["savingsAllocations"] as? JsonArray)?.map { it.jsonObject }?.map { o ->
            SavingsAllocation(o.long("id"), o.long("goalId"), o.long("amount"), LocalDate.parse(o.req("date")), o.str("memo") ?: "", o.longOrNull("createdAt") ?: 0)
        } ?: emptyList()
        val limits = (root["spendingLimits"] as? JsonArray)?.map { it.jsonObject }?.map { o ->
            SpendingLimit(o.long("id"), LimitTarget.valueOf(o.req("target")), o.longOrNull("targetId"), o.long("amount"),
                o.intOrNull("warnPercent") ?: 80, o.boolOrNull("active") ?: true, o.longOrNull("createdAt") ?: 0, o.longOrNull("updatedAt") ?: 0)
        } ?: emptyList()
        return FinanceData(accounts, categories, transactions, budgets, settings, loaded = true, rules = rules, goals = goals, allocations = allocations,
            limits = limits)
    }

    /** 요약값 일치 + 참조 무결성(거래·예산·규칙이 가리키는 계좌·카테고리가 파일 안에 있는지) 검사. */
    private fun verify(d: FinanceData, summary: JsonObject) {
        val s = summarize(d)
        val expected = Summary(summary.int("accounts"), summary.int("categories"), summary.int("transactions"),
            summary.int("budgets"), summary.intOrNull("recurringRules") ?: 0, summary.long("transactionAmountSum"), summary.long("openingBalanceSum"),
            summary.intOrNull("savingsGoals") ?: 0, summary.intOrNull("savingsAllocations") ?: 0, summary.longOrNull("allocationAmountSum") ?: 0)
        if (s != expected) throw FinanceException("백업 파일의 요약값이 내용과 맞지 않습니다(파일이 손상되었거나 편집됨).")
        val accountIds = d.accounts.map { it.id }.toSet()
        val categoryIds = d.categories.map { it.id }.toSet()
        fun checkAcc(id: Long?) { if (id != null && id !in accountIds) throw FinanceException("없는 계좌(#$id)를 가리키는 기록이 있습니다.") }
        fun checkCat(id: Long?) { if (id != null && id !in categoryIds) throw FinanceException("없는 카테고리(#$id)를 가리키는 기록이 있습니다.") }
        d.transactions.forEach { checkAcc(it.fromAccountId); checkAcc(it.toAccountId); checkCat(it.categoryId) }
        d.budgets.forEach { checkCat(it.categoryId); checkAcc(it.accountId) }
        d.rules.forEach { checkAcc(it.fromAccountId); checkAcc(it.toAccountId); checkCat(it.categoryId) }
        d.accounts.forEach { checkAcc(it.billingAccountId) }
        d.goals.forEach { checkAcc(it.accountId) }
        val goalIds = d.goals.map { it.id }.toSet()
        d.allocations.forEach { if (it.goalId !in goalIds) throw FinanceException("없는 저축 목표(#${it.goalId})의 배정 기록이 있습니다.") }
        d.limits.forEach { l ->
            when (l.target) {
                LimitTarget.CATEGORY -> checkCat(l.targetId ?: -1)
                LimitTarget.ACCOUNT -> checkAcc(l.targetId)
                LimitTarget.ALL -> Unit
            }
        }
        if (d.settings.paydayDay !in 1..31) throw FinanceException("급여 기준일 값이 올바르지 않습니다.")
        if (d.categories.isEmpty()) throw FinanceException("카테고리가 없는 백업은 복원할 수 없습니다.")
    }

    // ── JSON 읽기 도우미 (없는 필수 값은 예외 → "내용이 올바르지 않습니다") ──
    private fun JsonObject.value(key: String): JsonPrimitive? = (this[key] as? JsonPrimitive)?.takeIf { it !is JsonNull }
    private fun JsonObject.str(key: String): String? = value(key)?.takeIf { it.isString }?.content
    private fun JsonObject.req(key: String): String = str(key) ?: error("'$key' 값이 없습니다")
    private fun JsonObject.longOrNull(key: String): Long? = value(key)?.long
    private fun JsonObject.long(key: String): Long = longOrNull(key) ?: error("'$key' 값이 없습니다")
    private fun JsonObject.intOrNull(key: String): Int? = value(key)?.int
    private fun JsonObject.int(key: String): Int = intOrNull(key) ?: error("'$key' 값이 없습니다")
    private fun JsonObject.boolOrNull(key: String): Boolean? = value(key)?.boolean
    private fun JsonObject.bool(key: String): Boolean = boolOrNull(key) ?: error("'$key' 값이 없습니다")
    private fun JsonObject.obj(key: String): JsonObject = (this[key] as? JsonObject) ?: error("'$key' 항목이 없습니다")
    private fun JsonObject.arr(key: String): List<JsonObject> = ((this[key] as? JsonArray) ?: error("'$key' 항목이 없습니다")).map { it.jsonObject }

}
