package com.looin.finance.core.renewal

import com.looin.finance.core.calc.BalanceCalculator
import com.looin.finance.core.model.Account
import com.looin.finance.core.model.AccountRole
import com.looin.finance.core.model.AccountType
import com.looin.finance.core.model.Transaction
import com.looin.finance.core.model.TransactionType

/**
 * 새로 시작하기(리뉴얼): 지금 데이터에서 계좌와 "지금 잔액"만 가져오고 나머지(거래·예산·고정 지출 등)는 버린다.
 * 가져온 잔액은 새 계좌의 초기 잔고가 된다(외화 계좌는 외화 잔액 그대로).
 */
object FreshStart {
    data class Candidate(val source: Account, val balance: Long, val include: Boolean, val role: AccountRole)

    /** 처음 보여 줄 묶음 추측: 생활비 계산 대상이던 원화 통장 = 쓸 돈, 저축 계좌 = 저축, 나머지 = 따로 둔 돈. */
    fun guessRole(a: Account): AccountRole = when {
        a.includeInAvailable && a.canSpend -> AccountRole.SPEND
        a.type == AccountType.SAVINGS -> AccountRole.SAVINGS
        else -> AccountRole.ASIDE
    }

    fun candidates(accounts: List<Account>, transactions: List<Transaction>): List<Candidate> =
        accounts.filter { !it.archived }.sortedBy { it.sortOrder }.map { a ->
            val bal = BalanceCalculator.actualBalance(a, transactions)
            // 부채(카드 등)는 기본으로 빼 둔다(쓰는 사람이 다시 켤 수 있음)
            // 이미 정한 묶음이 있으면 그대로, 예전 데이터(모두 "쓸 돈"으로 들어옴)는 추측
            val role = if (a.role == AccountRole.SPEND && !(a.includeInAvailable && a.canSpend)) guessRole(a) else a.role
            Candidate(a, bal, include = !a.type.isLiability, role = role)
        }

    /** 고른 계좌를 새 계좌로. 카드 결제일·환율 기록 같은 예전 설정은 비운다. */
    fun build(chosen: List<Candidate>, now: Long): List<Account> = chosen.mapIndexed { i, c ->
        val role = if (c.role == AccountRole.SPEND && !c.source.canSpend) AccountRole.ASIDE else c.role
        c.source.copy(
            id = 0, openingBalance = c.balance, role = role,
            includeInAvailable = role == AccountRole.SPEND, archived = false, sortOrder = i,
            createdAt = now, updatedAt = now, billingDay = null, billingAccountId = null, openingRateX10000 = null,
        )
    }
}

/**
 * 내역 한 날짜의 줄 묶기: 합하면 0원인 움직임은 한 줄로 접어 읽기 쉽게 한다.
 *  - 같은 두 계좌 사이를 넣었다 뺀 옮김(예: 식비 주머니에 400,000 넣고 다시 400,000 뺌)
 *  - 들어온 돈이 그대로 따로 둔 돈으로 옮겨진 것(예: 카드 캐시백 +104 → 잔돈모으기 104)
 */
object HistoryFold {
    sealed interface Entry {
        val first: Transaction
        data class One(val tx: Transaction) : Entry { override val first get() = tx }
        data class Folded(val label: String, val txs: List<Transaction>) : Entry { override val first get() = txs.first() }
    }

    private fun Transaction.plainTransfer() = type == TransactionType.TRANSFER && !isCancelled && toAmount == null &&
        fromAccountId != null && toAccountId != null

    /** [dayTxs]: 한 날짜의 거래(보여 줄 순서대로). */
    fun fold(dayTxs: List<Transaction>, accounts: Map<Long, Account>): List<Entry> {
        val used = mutableSetOf<Long>()
        val folds = mutableMapOf<Long, Entry.Folded>() // 첫 거래 id → 접은 줄
        fun name(id: Long?) = id?.let { accounts[it]?.name } ?: "다른 계좌"
        fun isAside(id: Long?) = id?.let { accounts[it]?.role } .let { it != null && it != AccountRole.SPEND }

        // 1) 같은 두 계좌 사이에서 같은 금액을 넣고 뺀 짝(합 0). 짝은 계좌 쌍마다 한 줄로
        val transfers = dayTxs.filter { it.plainTransfer() }
        val paired = mutableMapOf<Set<Long>, MutableList<Transaction>>()
        transfers.forEach { t ->
            if (t.id in used) return@forEach
            val back = transfers.firstOrNull { o ->
                o.id != t.id && o.id !in used && o.amount == t.amount && o.fromAccountId == t.toAccountId && o.toAccountId == t.fromAccountId &&
                    o.isCompleted == t.isCompleted
            } ?: return@forEach
            used += t.id; used += back.id
            paired.getOrPut(setOf(t.fromAccountId!!, t.toAccountId!!)) { mutableListOf() } += listOf(t, back)
        }
        paired.forEach { (pair, list) ->
            val sorted = list.sortedBy { dayTxs.indexOf(it) }
            val other = pair.firstOrNull { isAside(it) } ?: sorted.first().toAccountId
            folds[sorted.first().id] = Entry.Folded("${name(other)}에 넣었다 뺌 ${list.size}건", sorted)
        }
        // 2) 들어온 돈이 같은 금액 그대로 따로 둔 돈으로(캐시백 → 잔돈모으기 등)
        val incomes = dayTxs.filter { it.type == TransactionType.INCOME && !it.isCancelled && it.id !in used }
        val outs = dayTxs.filter { it.plainTransfer() && it.id !in used && isAside(it.toAccountId) }.toMutableList()
        incomes.forEach { inc ->
            val out = outs.firstOrNull { it.amount == inc.amount && it.fromAccountId == inc.toAccountId && it.isCompleted == inc.isCompleted } ?: return@forEach
            outs -= out
            val pair = listOf(inc, out).sortedBy { dayTxs.indexOf(it) }
            folds[pair.first().id] = Entry.Folded("${inc.memo.ifBlank { "들어온 돈" }} → ${name(out.toAccountId)}", pair)
            used += inc.id; used += out.id
        }
        // 접은 줄은 묶음에서 가장 앞(최근) 거래 자리에, 이미 접은 묶음의 나머지는 생략
        val groupedRows = folds.values.associateBy { f -> f.txs.minBy { dayTxs.indexOf(it) }.id }
        return dayTxs.mapNotNull { t ->
            groupedRows[t.id] ?: if (t.id in used) null else Entry.One(t)
        }
    }
}
