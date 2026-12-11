package com.looin.finance.data

import com.looin.finance.core.calc.BalanceCalculator
import com.looin.finance.core.model.Account
import com.looin.finance.core.model.AccountRole
import com.looin.finance.core.model.AccountType
import com.looin.finance.core.model.CategoryKind
import com.looin.finance.core.model.KRW
import com.looin.finance.core.model.TransactionType
import com.looin.finance.core.money.MoneyFormat
import com.looin.finance.core.recurring.Frequency
import com.looin.finance.core.recurring.RecurringRule
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Claude 와 함께 고치기(백업 파일을 주고받지 않고):
 *  1. [summary]: 계좌·잔액·묶음·고정 지출·예정을 짧은 글로(거래 내역은 넣지 않음) → 대화에 붙여 넣기
 *  2. Claude 가 준 변경 코드("PEZBANK-CHANGE v1" + JSON)를 [parse] 로 읽어 바뀔 내용을 미리 보여 주고
 *  3. 확인하면 [FinanceRepository.applyChanges] 로 그 부분만 바꾼다(전체를 덮어쓰지 않음)
 */
object ChangeCode {
    const val MARKER = "PEZBANK-CHANGE v1"

    /** 계좌·고정 지출 등을 가리키는 번호: 숫자, "A3"/"R2"/"P7", 또는 같은 코드에서 새로 만든 계좌의 ref. */
    sealed interface AccountRef { data class Id(val id: Long) : AccountRef; data class New(val ref: String) : AccountRef }

    sealed interface Op {
        data class UpdateAccount(val id: Long, val name: String?, val role: AccountRole?, val group: String?, val memo: String?, val rate: Long? = null) : Op
        /** [rate]: 외화 계좌의 넣은 시점(평균) 환율(1 외화당 원 × 10,000) — 원화 원금·환율 변동 계산에 쓴다. */
        data class AddAccount(val ref: String?, val name: String, val role: AccountRole, val type: AccountType, val currency: String, val balance: Long, val group: String,
                              val rate: Long? = null) : Op
        data class SetBalance(val id: Long, val balance: Long, val date: LocalDate, val memo: String) : Op
        data class Archive(val id: Long) : Op
        data class AddRule(val rule: RecurringRule, val from: AccountRef?, val to: AccountRef?) : Op
        data class UpdateRule(val rule: RecurringRule, val from: AccountRef?, val to: AccountRef?) : Op
        data class DeleteRule(val id: Long) : Op
        data class AddPlanned(val type: TransactionType, val amount: Long, val date: LocalDate, val from: AccountRef?, val to: AccountRef?, val categoryId: Long?, val memo: String) : Op
        data class SetPayday(val day: Int) : Op
    }

    /** 읽은 결과: 바꿀 것([ops]), 사람이 읽는 설명([lines], ops 와 같은 순서), 오류([errors] 가 있으면 적용하지 않음). */
    data class Parsed(val ops: List<Op>, val lines: List<String>, val errors: List<String>) {
        val ok: Boolean get() = errors.isEmpty() && ops.isNotEmpty()
    }

    // ── 요약 ─────────────────────────────────────────────

    fun summary(d: FinanceData, today: LocalDate): String = buildString {
        appendLine("페즈뱅크 요약 v1 · $today · 한 달 시작일 매월 ${d.settings.paydayDay}일")
        appendLine("[계좌] 번호 | 이름 | 묶음 | 종류 | 통화 | 지금 잔액 | 묶음 이름")
        d.accounts.forEach { a ->
            val bal = BalanceCalculator.actualBalance(a, d.transactions)
            appendLine("A${a.id} | ${a.name}${if (a.archived) " (보관)" else ""} | ${a.role.label} | ${a.type.label} | ${a.currency} | " +
                "${MoneyFormat.number(bal, a.currency)} | ${a.groupName.ifBlank { "-" }}")
        }
        appendLine("[고정 지출] 번호 | 이름 | 유형 | 반복 | 금액 | 계좌 | 자동이체 | 시작~끝")
        d.rules.filter { it.active }.forEach { r ->
            val acc = when (r.type) {
                TransactionType.TRANSFER -> "A${r.fromAccountId} → A${r.toAccountId}"
                TransactionType.INCOME -> "→ A${r.toAccountId}"
                else -> "A${r.fromAccountId} →"
            }
            appendLine("R${r.id} | ${r.name} | ${r.type.label} | ${r.scheduleLabel} | ${MoneyFormat.number(r.amount, r.currency)} | $acc | " +
                "${if (r.autoComplete) "예" else "아니오"} | ${r.startDate}~${r.endDate ?: ""}")
        }
        appendLine("[예정] 번호 | 날짜 | 내용 | 유형 | 금액 | 계좌 (한 번만 나갈 돈, 오늘 이후·지난 미처리)")
        d.transactions.filter { it.isPlanned && it.recurringId == null }.sortedBy { it.date }.forEach { t ->
            appendLine("P${t.id} | ${t.date} | ${t.memo.ifBlank { d.categoryName(t.categoryId) }} | ${t.type.label} | " +
                "${MoneyFormat.number(t.amount, t.currency)} | A${t.fromAccountId ?: t.toAccountId}")
        }
        val active = d.categories.filter { !it.archived }
        appendLine("[카테고리] 지출: ${active.filter { it.kind == CategoryKind.EXPENSE }.joinToString { it.name }} / 수입: ${active.filter { it.kind == CategoryKind.INCOME }.joinToString { it.name }}")
    }

    // ── 변경 코드 읽기 ────────────────────────────────────

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun parse(text: String, d: FinanceData, today: LocalDate): Parsed {
        val start = text.indexOf('{')
        if (start < 0) return Parsed(emptyList(), emptyList(), listOf("변경 코드를 찾을 수 없어요. '$MARKER' 다음의 { … } 부분까지 붙여 넣어 주세요."))
        val root = runCatching { json.parseToJsonElement(text.substring(start, text.lastIndexOf('}') + 1)).jsonObject }
            .getOrElse { return Parsed(emptyList(), emptyList(), listOf("변경 코드 형식이 올바르지 않아요(JSON).")) }
        val items = root["changes"]?.let { runCatching { it.jsonArray }.getOrNull() } ?: return Parsed(emptyList(), emptyList(), listOf("'changes' 목록이 없어요."))
        val ops = mutableListOf<Op>(); val lines = mutableListOf<String>(); val errors = mutableListOf<String>()
        val newRefs = mutableMapOf<String, String>() // ref → 새 계좌 이름
        items.forEachIndexed { i, el ->
            val o = runCatching { el.jsonObject }.getOrNull()
            if (o == null) { errors += "${i + 1}번: 항목 형식이 올바르지 않아요."; return@forEachIndexed }
            runCatching { readOp(o, d, today, newRefs) }
                .onSuccess { (op, line) -> ops += op; lines += line }
                .onFailure { errors += "${i + 1}번 (${o.s("op") ?: "?"}): ${it.message}" }
        }
        return Parsed(ops, lines, errors)
    }

    private fun JsonObject.s(k: String): String? = (this[k] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() && it != "null" }
    private fun JsonObject.has(k: String) = this[k] != null

    private fun idOf(v: String?, prefix: String): Long? = v?.trim()?.removePrefix(prefix)?.removePrefix(prefix.lowercase())?.toLongOrNull()

    private fun role(v: String): AccountRole = when (v.replace(" ", "").uppercase()) {
        "쓸돈", "SPEND" -> AccountRole.SPEND
        "따로둔돈", "ASIDE" -> AccountRole.ASIDE
        "저축", "SAVINGS" -> AccountRole.SAVINGS
        else -> error("묶음 '$v'를 알 수 없어요(쓸 돈·따로 둔 돈·저축).")
    }

    private fun txType(v: String): TransactionType = when (v.replace(" ", "").uppercase()) {
        "지출", "EXPENSE" -> TransactionType.EXPENSE
        "수입", "INCOME" -> TransactionType.INCOME
        "옮김", "이체", "TRANSFER" -> TransactionType.TRANSFER
        else -> error("유형 '$v'를 알 수 없어요(지출·수입·옮김).")
    }

    private fun frequency(v: String): Frequency = when (v.replace(" ", "").uppercase()) {
        "매일", "DAILY" -> Frequency.DAILY
        "매주", "WEEKLY" -> Frequency.WEEKLY
        "매월", "MONTHLY" -> Frequency.MONTHLY
        else -> error("반복 '$v'를 알 수 없어요(매일·매주·매월).")
    }

    private val weekdays = mapOf("월" to DayOfWeek.MONDAY, "화" to DayOfWeek.TUESDAY, "수" to DayOfWeek.WEDNESDAY, "목" to DayOfWeek.THURSDAY,
        "금" to DayOfWeek.FRIDAY, "토" to DayOfWeek.SATURDAY, "일" to DayOfWeek.SUNDAY)

    private fun weekday(v: String): DayOfWeek = weekdays[v.trim().take(1)] ?: DayOfWeek.entries.firstOrNull { it.name.startsWith(v.trim().uppercase().take(3)) }
        ?: error("요일 '$v'를 알 수 없어요.")

    private fun date(v: String?, today: LocalDate): LocalDate = v?.let { runCatching { LocalDate.parse(it) }.getOrElse { error("날짜 '$v'는 2026-12-24 꼴로 적어 주세요.") } } ?: today

    private fun amount(o: JsonObject, key: String, currency: String): Long {
        val raw = (o[key] as? JsonPrimitive)?.contentOrNull ?: error("'$key'(금액)가 없어요.")
        return MoneyFormat.parse(raw.replace("원", ""), currency) ?: error("금액 '$raw'를 읽을 수 없어요.")
    }

    /**
     * 외화 계좌의 넣은 시점 환율: "rate"(1 외화당 원, 예: 9.12) 또는 "principal"(넣은 원화 원금 → 잔액으로 나눠 평균 환율).
     * 원화 계좌면 null.
     */
    private fun rateOf(o: JsonObject, currency: String): Long? {
        if (currency == KRW) return null
        o.s("rate")?.let { return com.looin.finance.core.money.Fx.parseRate(it) ?: error("환율 '$it'는 9.1234 꼴로 적어 주세요.") }
        val principal = o.s("principal") ?: return null
        val krw = MoneyFormat.parse(principal.replace("원", "")) ?: error("원금 '$principal'을 읽을 수 없어요.")
        val bal = if (o.has("balance")) amount(o, "balance", currency) else error("원금으로 환율을 구하려면 잔액(balance)도 있어야 해요.")
        return com.looin.finance.core.money.Fx.rateOf(krw, bal, currency) ?: error("원금·잔액으로 환율을 구할 수 없어요.")
    }

    private fun account(d: FinanceData, v: String?, newRefs: Map<String, String>): Pair<AccountRef, String>? {
        if (v == null) return null
        if (v in newRefs) return AccountRef.New(v) to newRefs.getValue(v)
        val id = idOf(v, "A") ?: d.accounts.firstOrNull { it.name == v }?.id ?: error("계좌 '$v'를 찾을 수 없어요.")
        val a = d.accountById[id] ?: error("계좌 A$id 를 찾을 수 없어요.")
        return AccountRef.Id(id) to a.name
    }

    private fun category(d: FinanceData, name: String?, type: TransactionType): Long? {
        if (name == null || type == TransactionType.TRANSFER) return null
        val kind = if (type == TransactionType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
        return d.categories.firstOrNull { it.name == name && it.kind == kind && !it.archived }?.id ?: error("카테고리 '$name'을(를) 찾을 수 없어요.")
    }

    private fun readOp(o: JsonObject, d: FinanceData, today: LocalDate, newRefs: MutableMap<String, String>): Pair<Op, String> {
        fun acc(id: String?): Account {
            val n = idOf(id, "A") ?: d.accounts.firstOrNull { it.name == id }?.id ?: error("계좌 '${id ?: ""}'를 찾을 수 없어요.")
            return d.accountById[n] ?: error("계좌 A$n 을(를) 찾을 수 없어요.")
        }
        return when (o.s("op")) {
            "account.update" -> {
                val a = acc(o.s("id"))
                val r = o.s("role")?.let(::role)
                val parts = listOfNotNull(
                    o.s("name")?.let { "이름 → $it" },
                    r?.let { "묶음 ${a.role.label} → ${it.label}" + if (it == AccountRole.SPEND && !a.canSpend) " (외화·부채는 쓸 돈이 될 수 없어 따로 둔 돈)" else "" },
                    if (o.has("group")) "묶음 이름 → ${o.s("group") ?: "(없음)"}" else null,
                    o.s("memo")?.let { "메모 → $it" },
                    rateOf(o, a.currency)?.let { "넣은 시점 환율 → ${com.looin.finance.core.money.Fx.rateLabel(a.currency, it)}" },
                )
                if (parts.isEmpty()) error("바꿀 내용이 없어요.")
                Op.UpdateAccount(a.id, o.s("name"), r, if (o.has("group")) o.s("group") ?: "" else null, o.s("memo"), rateOf(o, a.currency)) to "${a.name}: ${parts.joinToString(", ")}"
            }
            "account.add" -> {
                val name = o.s("name") ?: error("이름이 없어요.")
                val r = role(o.s("role") ?: "따로 둔 돈")
                val cur = o.s("currency")?.uppercase() ?: KRW
                val type = o.s("type")?.let { t -> AccountType.entries.firstOrNull { it.name == t.uppercase() || it.label == t } ?: error("종류 '$t'를 알 수 없어요.") }
                    ?: if (cur != KRW) AccountType.FOREIGN else if (r == AccountRole.SPEND) AccountType.CHECKING else AccountType.SAVINGS
                val bal = if (o.has("balance")) amount(o, "balance", cur) else 0L
                o.s("ref")?.let { newRefs[it] = name }
                val rate = rateOf(o, cur)
                Op.AddAccount(o.s("ref"), name, r, type, cur, bal, o.s("group") ?: "", rate) to
                    "계좌 추가: $name (${r.label}, 잔액 ${MoneyFormat.format(bal, cur)}${o.s("group")?.let { ", 묶음 이름 $it" } ?: ""}" +
                        (rate?.let { ", 넣은 시점 환율 ${com.looin.finance.core.money.Fx.rateLabel(cur, it)} → 원금 ${MoneyFormat.format(com.looin.finance.core.money.Fx.toKrw(bal, cur, it))}" } ?: "") + ")"
            }
            "account.balance" -> {
                val a = acc(o.s("id"))
                val bal = amount(o, "balance", a.currency)
                val now = BalanceCalculator.actualBalance(a, d.transactions)
                val dt = date(o.s("date"), today)
                if (dt > today) error("잔고 맞추기는 오늘 이후 날짜로 할 수 없어요.")
                Op.SetBalance(a.id, bal, dt, o.s("memo") ?: "잔고 맞추기") to
                    "${a.name}: 잔액 ${MoneyFormat.format(now, a.currency)} → ${MoneyFormat.format(bal, a.currency)} (${MoneyFormat.format(bal - now, a.currency, signed = true)}, ${o.s("memo") ?: "잔고 맞추기"})"
            }
            "account.archive" -> { val a = acc(o.s("id")); Op.Archive(a.id) to "${a.name}: 보관(목록에서 숨김)" }
            "rule.add", "rule.update" -> {
                val existing = if (o.s("op") == "rule.update") {
                    val id = idOf(o.s("id"), "R") ?: error("고정 지출 번호(id)가 없어요.")
                    d.rules.firstOrNull { it.id == id } ?: error("고정 지출 R$id 을(를) 찾을 수 없어요.")
                } else null
                val type = o.s("type")?.let(::txType) ?: existing?.type ?: error("유형(type)이 없어요.")
                val fromP = if (o.has("from")) account(d, o.s("from"), newRefs) else existing?.fromAccountId?.let { AccountRef.Id(it) to (d.accountById[it]?.name ?: "?") }
                val toP = if (o.has("to")) account(d, o.s("to"), newRefs) else existing?.toAccountId?.let { AccountRef.Id(it) to (d.accountById[it]?.name ?: "?") }
                val freq = o.s("frequency")?.let(::frequency) ?: existing?.frequency ?: Frequency.MONTHLY
                val currency = (fromP?.first as? AccountRef.Id)?.let { d.accountById[it.id]?.currency }
                    ?: (toP?.first as? AccountRef.Id)?.let { d.accountById[it.id]?.currency } ?: existing?.currency ?: KRW
                val rule = (existing ?: RecurringRule(name = "", type = type, amount = 0, startDate = today)).copy(
                    name = o.s("name") ?: existing?.name ?: error("이름(name)이 없어요."),
                    type = type,
                    amount = if (o.has("amount")) amount(o, "amount", currency) else existing?.amount ?: error("금액(amount)이 없어요."),
                    currency = currency,
                    fromAccountId = null, toAccountId = null, // 계좌는 적용할 때 채운다(새 계좌 ref)
                    categoryId = if (o.has("category")) category(d, o.s("category"), type) else existing?.categoryId,
                    frequency = freq,
                    interval = o.s("interval")?.toIntOrNull() ?: existing?.interval ?: 1,
                    dayOfMonth = if (freq == Frequency.MONTHLY) (o.s("day")?.toIntOrNull() ?: existing?.dayOfMonth ?: error("매월 반복일(day)이 없어요.")) else null,
                    dayOfWeek = if (freq == Frequency.WEEKLY) (o.s("weekday")?.let(::weekday) ?: existing?.dayOfWeek ?: error("요일(weekday)이 없어요.")) else null,
                    startDate = if (o.has("start")) date(o.s("start"), today) else existing?.startDate ?: today,
                    endDate = if (o.has("end")) o.s("end")?.let { date(it, today) } else existing?.endDate,
                    autoComplete = (o["autopay"] as? JsonPrimitive)?.booleanOrNull ?: existing?.autoComplete ?: false,
                    memo = o.s("memo") ?: existing?.memo ?: "",
                )
                when (type) {
                    TransactionType.TRANSFER -> if (fromP == null || toP == null) error("옮김은 from·to 계좌가 모두 있어야 해요.")
                    TransactionType.EXPENSE -> if (fromP == null) error("지출은 from 계좌가 있어야 해요.")
                    TransactionType.INCOME -> if (toP == null) error("수입은 to 계좌가 있어야 해요.")
                    else -> error("고정 지출은 지출·수입·옮김만 돼요.")
                }
                val accText = when (type) { TransactionType.TRANSFER -> "${fromP!!.second} → ${toP!!.second}"; TransactionType.INCOME -> "→ ${toP!!.second}"; else -> "${fromP!!.second}에서" }
                val desc = "${rule.name} · ${rule.scheduleLabel} ${MoneyFormat.format(rule.amount, currency)} · ${type.label} $accText" +
                    (if (rule.autoComplete) " · 자동이체" else "") + " · ${rule.startDate}부터"
                val fromRef = if (type == TransactionType.INCOME) null else fromP?.first
                val toRef = if (type == TransactionType.EXPENSE) null else toP?.first
                if (existing == null) Op.AddRule(rule, fromRef, toRef) to "고정 지출 추가: $desc"
                else Op.UpdateRule(rule, fromRef, toRef) to "고정 지출 수정(R${existing.id}): $desc"
            }
            "rule.delete" -> {
                val id = idOf(o.s("id"), "R") ?: error("고정 지출 번호(id)가 없어요.")
                val r = d.rules.firstOrNull { it.id == id } ?: error("고정 지출 R$id 을(를) 찾을 수 없어요.")
                Op.DeleteRule(id) to "고정 지출 삭제: ${r.name}(앞으로의 예정도 지움)"
            }
            "planned.add" -> {
                val type = txType(o.s("type") ?: "지출")
                val fromP = if (type == TransactionType.INCOME) null else account(d, o.s("from"), newRefs) ?: error("from 계좌가 없어요.")
                val toP = if (type == TransactionType.EXPENSE) null else account(d, o.s("to"), newRefs) ?: error("to 계좌가 없어요.")
                val cur = ((fromP ?: toP)?.first as? AccountRef.Id)?.let { d.accountById[it.id]?.currency } ?: KRW
                val amt = amount(o, "amount", cur)
                val dt = date(o.s("date"), today)
                val memo = o.s("memo") ?: ""
                Op.AddPlanned(type, amt, dt, fromP?.first, toP?.first, category(d, o.s("category"), type), memo) to
                    "예정 추가: $dt ${memo.ifBlank { type.label }} ${MoneyFormat.format(amt, cur)} (${listOfNotNull(fromP?.second, toP?.second).joinToString(" → ")})"
            }
            "settings.payday" -> {
                val day = o.s("day")?.toIntOrNull()?.takeIf { it in 1..31 } ?: error("한 달 시작일(day)은 1~31이에요.")
                Op.SetPayday(day) to "한 달 시작일: 매월 ${d.settings.paydayDay}일 → ${day}일"
            }
            null -> error("op 가 없어요.")
            else -> error("알 수 없는 변경 '${o.s("op")}'")
        }
    }

    /** 변경 코드 예시(설명용). */
    fun example(): String = """
        $MARKER
        {"changes":[
          {"op":"account.update","id":"A2","role":"쓸 돈","group":"토스뱅크 나눠모으기"},
          {"op":"rule.add","name":"키워봐요 31일적금","type":"옮김","amount":5000,"from":"A1","to":"A7","frequency":"매일","autopay":true}
        ]}
    """.trimIndent()

    @Suppress("unused") private fun JsonElement.str() = jsonPrimitive.contentOrNull
}
