package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.*
import com.example.data.api.GenerateContentRequest
import com.example.data.api.Content
import com.example.data.api.Part
import com.example.data.api.RetrofitClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

sealed interface InsightUiState {
    object Idle : InsightUiState
    object Loading : InsightUiState
    data class Success(val insight: String) : InsightUiState
    data class Error(val message: String) : InsightUiState
}

class ExpenseViewModel(application: Application) : AndroidViewModel(application) {

    private val database: ExpenseDatabase by lazy {
        androidx.room.Room.databaseBuilder(
            application,
            ExpenseDatabase::class.java,
            "expense_buddy_db"
        ).fallbackToDestructiveMigration().build()
    }

    private val repository: ExpenseRepository by lazy {
        ExpenseRepository(database.expenseDao())
    }

    // Current Date details for default month filtering
    private val currentMonthYear: String
        get() {
            val sdf = SimpleDateFormat("MM-yyyy", Locale.getDefault())
            return sdf.format(Date())
        }

    // State Flows mapping to DB
    val allExpenses = repository.allExpenses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allSavingsGoals = repository.allSavingsGoals
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allSubscriptions = repository.allSubscriptions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allBillSplits = repository.allBillSplits
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAchievements = repository.allAchievements
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val currentBudgets = repository.getBudgetsForMonth(currentMonthYear)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // UI-driven states
    private val _insightUiState = MutableStateFlow<InsightUiState>(InsightUiState.Idle)
    val insightUiState: StateFlow<InsightUiState> = _insightUiState.asStateFlow()

    private val _currentTab = MutableStateFlow(0) // 0: Home, 1: Expenses, 2: Savings/Subs, 3: Splits, 4: Insights/Badges
    val currentTab: StateFlow<Int> = _currentTab.asStateFlow()

    init {
        viewModelScope.launch {
            // Seed achievements if database is empty
            repository.allAchievements.first().let { list ->
                if (list.isEmpty()) {
                    repository.seedAchievements()
                }
            }
            // Seed a default monthly budget limit of $500 overall if none exists
            repository.getBudgetsForMonth(currentMonthYear).first().let { budgets ->
                if (budgets.none { it.category == "OVERALL" }) {
                    repository.insertBudget(
                        BudgetEntity(
                            category = "OVERALL",
                            amountLimit = 500.0,
                            monthYear = currentMonthYear
                        )
                    )
                }
            }
        }
    }

    fun setTab(index: Int) {
        _currentTab.value = index
    }

    // Expense actions
    fun addExpense(title: String, amount: Double, category: String, note: String = "", splitWith: String = "", isSplit: Boolean = false) {
        viewModelScope.launch {
            repository.insertExpense(
                ExpenseEntity(
                    title = title,
                    amount = amount,
                    category = category,
                    date = System.currentTimeMillis(),
                    note = note,
                    splitWith = splitWith,
                    isSplit = isSplit
                )
            )
            checkBudgetLimits()
        }
    }

    fun deleteExpense(id: Int) {
        viewModelScope.launch {
            repository.deleteExpenseById(id)
        }
    }

    // Budget actions
    fun updateOverallBudget(amount: Double) {
        viewModelScope.launch {
            repository.insertBudget(
                BudgetEntity(
                    category = "OVERALL",
                    amountLimit = amount,
                    monthYear = currentMonthYear
                )
            )
        }
    }

    fun updateCategoryBudget(category: String, amount: Double) {
        viewModelScope.launch {
            repository.insertBudget(
                BudgetEntity(
                    category = category,
                    amountLimit = amount,
                    monthYear = currentMonthYear
                )
            )
        }
    }

    fun getDailyAllowanceFlow(): Flow<Double> {
        return combine(allExpenses, currentBudgets) { expenses, budgets ->
            val overallBudget = budgets.find { it.category == "OVERALL" }?.amountLimit ?: 500.0
            
            val cal = Calendar.getInstance()
            val currentMonth = cal.get(Calendar.MONTH)
            val currentYear = cal.get(Calendar.YEAR)
            val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
            val remainingDays = (daysInMonth - dayOfMonth + 1).toDouble()

            val totalSpendThisMonth = expenses.filter {
                val date = Date(it.date)
                val c = Calendar.getInstance().apply { time = date }
                c.get(Calendar.MONTH) == currentMonth && c.get(Calendar.YEAR) == currentYear
            }.sumOf { it.amount }

            val remainingMoney = overallBudget - totalSpendThisMonth
            if (remainingMoney > 0) remainingMoney / remainingDays else 0.0
        }
    }

    private suspend fun checkBudgetLimits() {
        val expenses = repository.allExpenses.first()
        val budgets = repository.getBudgetsForMonth(currentMonthYear).first()
        val overallBudget = budgets.find { it.category == "OVERALL" } ?: return

        // Compute current month expenses
        val cal = Calendar.getInstance()
        val currentMonth = cal.get(Calendar.MONTH)
        val currentYear = cal.get(Calendar.YEAR)

        val totalSpendThisMonth = expenses.filter {
            val date = Date(it.date)
            val c = Calendar.getInstance().apply { time = date }
            c.get(Calendar.MONTH) == currentMonth && c.get(Calendar.YEAR) == currentYear
        }.sumOf { it.amount }

        if (totalSpendThisMonth <= overallBudget.amountLimit) {
            repository.triggerBudgetSaverAchievement()
        }
    }

    // Savings actions
    fun addSavingsGoal(title: String, target: Double, deadlineDays: Int) {
        viewModelScope.launch {
            val deadline = System.currentTimeMillis() + (deadlineDays.toLong() * 24 * 60 * 60 * 1000)
            repository.insertSavingsGoal(
                SavingsGoalEntity(
                    title = title,
                    targetAmount = target,
                    currentAmount = 0.0,
                    deadline = deadline
                )
            )
        }
    }

    fun addSavingsContribution(id: Int, contribution: Double) {
        viewModelScope.launch {
            val goal = repository.allSavingsGoals.first().find { it.id == id } ?: return@launch
            val newAmount = goal.currentAmount + contribution
            repository.updateSavingsProgress(id, newAmount)
        }
    }

    fun deleteSavingsGoal(id: Int) {
        viewModelScope.launch {
            repository.deleteSavingsGoalById(id)
        }
    }

    // Subscription actions
    fun addSubscription(name: String, amount: Double, recurrence: String, daysOffset: Int) {
        viewModelScope.launch {
            val nextBillingDate = System.currentTimeMillis() + (daysOffset.toLong() * 24 * 60 * 60 * 1000)
            repository.insertSubscription(
                SubscriptionEntity(
                    name = name,
                    amount = amount,
                    billingDate = nextBillingDate,
                    recurrence = recurrence,
                    isAutoPay = true
                )
            )
        }
    }

    fun deleteSubscription(id: Int) {
        viewModelScope.launch {
            repository.deleteSubscriptionById(id)
        }
    }

    // Split bills
    fun addBillSplit(title: String, total: Double, participants: String, paidBy: String) {
        viewModelScope.launch {
            repository.insertBillSplit(
                FriendBillSplitEntity(
                    title = title,
                    totalAmount = total,
                    participants = participants,
                    paidBy = paidBy,
                    isSettled = false,
                    date = System.currentTimeMillis()
                )
            )
        }
    }

    fun settleBillSplit(id: Int) {
        viewModelScope.launch {
            repository.updateBillSplitSettleStatus(id, true)
        }
    }

    fun deleteBillSplit(id: Int) {
        viewModelScope.launch {
            repository.deleteBillSplitById(id)
        }
    }

    // Gemini API AI-powered Spending Insights
    fun generateSpendingInsights() {
        viewModelScope.launch {
            _insightUiState.value = InsightUiState.Loading

            // Fetch current state summaries for prompt context
            val expenses = allExpenses.value
            val budgets = currentBudgets.value
            val savings = allSavingsGoals.value
            val subs = allSubscriptions.value
            val splits = allBillSplits.value

            val overallLimit = budgets.find { it.category == "OVERALL" }?.amountLimit ?: 500.0

            // Filter for current month's spending
            val cal = Calendar.getInstance()
            val currentMonth = cal.get(Calendar.MONTH)
            val currentYear = cal.get(Calendar.YEAR)
            val monthlyExpenses = expenses.filter {
                val date = Date(it.date)
                val c = Calendar.getInstance().apply { time = date }
                c.get(Calendar.MONTH) == currentMonth && c.get(Calendar.YEAR) == currentYear
            }

            val totalIncomeSpent = monthlyExpenses.sumOf { it.amount }

            // Category breakdown
            val categorySum = monthlyExpenses.groupBy { it.category }
                .mapValues { entry -> entry.value.sumOf { it.amount } }

            val categoriesStr = categorySum.entries.joinToString { "${it.key}: $${it.value}" }
            val savingsStr = savings.joinToString { "${it.title}: Saved $${it.currentAmount} of $${it.targetAmount}" }
            val subsStr = subs.joinToString { "${it.name}: $${it.amount}/${it.recurrence}" }
            val splitsStr = splits.joinToString { "${it.title}: $${it.totalAmount} (Split with ${it.participants}, Paid by: ${it.paidBy}, Settled: ${it.isSettled})" }

            val prompt = """
                You are ExpenseBuddy, a highly engaging and slightly cheeky campus finance assistant built specifically for college students. Your job is to help them navigate the wild ride of student budgets with practical, highly relevant advice.
                
                Please review this student's monthly finances:
                - Overall Monthly Limit: ${'$'}${overallLimit}
                - Total Spent This Month: ${'$'}${totalIncomeSpent}
                - Category Breakdown: $categoriesStr
                - Savings Progress: $savingsStr
                - Subscriptions Reminders: $subsStr
                - Friends Bill Splits: $splitsStr
                
                Generate exactly 3 bullet points with direct campus-adapted advice. 
                Keep it high energy, supportive, and clever. For example, mention buying second-hand textbooks, bulk batch cooking ramen, cutting back on too many late-night coffee runs, sharing streaming subscriptions, or seeking out local student campus discounts.
                
                Avoid markdown styling like double stars (**), hashtag titles, or heavy formatting. Keep each bullet brief, readable, and witty. Put empty lines between bullet lines.
            """.trimIndent()

            val apiKey = BuildConfig.GEMINI_API_KEY
            if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
                // Emulate fallback if API key is not configured yet
                withContext(Dispatchers.Default) {
                    kotlinx.coroutines.delay(2000)
                    val mockAdvice = """
                        - Great start! You've tracked your campus spending. Make sure to set a strict budget for Campus Social and transport so you don't overspend on weekend hangouts.
                        
                        - Sharing is Caring. Review your subscription list (${subs.joinToString { it.name }.ifEmpty { "active streaming services" }}). Can you share family pack subscriptions with your flatmates or use student discount schemes?
                        
                        - Smart Splitter. Keep those split bills updated with Alice, Bob, or other peers. Settling peer splits quickly keeps your credit trust high and wallet clean!
                    """.trimIndent()
                    _insightUiState.value = InsightUiState.Success(mockAdvice)
                    repository.triggerExploreAiAchievement()
                }
                return@launch
            }

            try {
                val response = withContext(Dispatchers.IO) {
                    val request = GenerateContentRequest(
                        contents = listOf(
                            Content(
                                parts = listOf(
                                    Part(text = prompt)
                                )
                            )
                        )
                    )
                    RetrofitClient.service.generateContent(apiKey, request)
                }

                val aiText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                if (aiText != null) {
                    _insightUiState.value = InsightUiState.Success(aiText)
                    repository.triggerExploreAiAchievement()
                } else {
                    _insightUiState.value = InsightUiState.Error("No insights generated. Try again!")
                }
            } catch (e: Exception) {
                _insightUiState.value = InsightUiState.Error("Failed to fetch insights: ${e.message}")
            }
        }
    }
}
