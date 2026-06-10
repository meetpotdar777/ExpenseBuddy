package com.example.data

import kotlinx.coroutines.flow.Flow

class ExpenseRepository(private val expenseDao: ExpenseDao) {

    val allExpenses: Flow<List<ExpenseEntity>> = expenseDao.getAllExpensesFlow()
    val allSavingsGoals: Flow<List<SavingsGoalEntity>> = expenseDao.getAllSavingsGoalsFlow()
    val allSubscriptions: Flow<List<SubscriptionEntity>> = expenseDao.getAllSubscriptionsFlow()
    val allBillSplits: Flow<List<FriendBillSplitEntity>> = expenseDao.getAllBillSplitsFlow()
    val allAchievements: Flow<List<AchievementEntity>> = expenseDao.getAllAchievementsFlow()

    fun getBudgetsForMonth(monthYear: String): Flow<List<BudgetEntity>> {
        return expenseDao.getBudgetsForMonthFlow(monthYear)
    }

    suspend fun insertExpense(expense: ExpenseEntity): Long {
        val id = expenseDao.insertExpense(expense)
        // Unlock first expense achievement
        unlockAchievement("FIRST_EXPENSE")
        return id
    }

    suspend fun deleteExpenseById(id: Int) {
        expenseDao.deleteExpenseById(id)
    }

    suspend fun insertBudget(budget: BudgetEntity) {
        expenseDao.insertBudget(budget)
    }

    suspend fun deleteBudgetById(id: Int) {
        expenseDao.deleteBudgetById(id)
    }

    suspend fun insertSavingsGoal(goal: SavingsGoalEntity) {
        expenseDao.insertSavingsGoal(goal)
    }

    suspend fun updateSavingsProgress(id: Int, currentAmount: Double) {
        expenseDao.updateSavingsProgress(id, currentAmount)
        if (currentAmount >= 100.0) {
            unlockAchievement("SAVER_100")
        }
    }

    suspend fun deleteSavingsGoalById(id: Int) {
        expenseDao.deleteSavingsGoalById(id)
    }

    suspend fun insertSubscription(subscription: SubscriptionEntity) {
        expenseDao.insertSubscription(subscription)
    }

    suspend fun deleteSubscriptionById(id: Int) {
        expenseDao.deleteSubscriptionById(id)
    }

    suspend fun insertBillSplit(billSplit: FriendBillSplitEntity) {
        expenseDao.insertBillSplit(billSplit)
    }

    suspend fun updateBillSplitSettleStatus(id: Int, isSettled: Boolean) {
        expenseDao.updateBillSplitSettleStatus(id, isSettled)
        if (isSettled) {
            unlockAchievement("GOOD_FRIEND")
        }
    }

    suspend fun deleteBillSplitById(id: Int) {
        expenseDao.deleteBillSplitById(id)
    }

    private suspend fun unlockAchievement(typeKey: String) {
        expenseDao.unlockAchievement(typeKey, System.currentTimeMillis())
    }

    suspend fun triggerExploreAiAchievement() {
        unlockAchievement("EXPLORE_AI")
    }

    suspend fun triggerBudgetSaverAchievement() {
        unlockAchievement("BUDGET_SAVER")
    }

    suspend fun seedAchievements() {
        val initialList = listOf(
            AchievementEntity(
                typeKey = "FIRST_EXPENSE",
                title = "Penny Pinched",
                description = "Tracked your very first expense as a student!"
            ),
            AchievementEntity(
                typeKey = "SAVER_100",
                title = "Stash Builder",
                description = "Saved your first $100 in saving goals."
            ),
            AchievementEntity(
                typeKey = "EXPLORE_AI",
                title = "Insight Hunter",
                description = "Generated student spending insights powered by Gemini!"
            ),
            AchievementEntity(
                typeKey = "GOOD_FRIEND",
                title = "Fair & Square",
                description = "Settled a split bill successfully with your peer group."
            ),
            AchievementEntity(
                typeKey = "BUDGET_SAVER",
                title = "Frugal Scholar",
                description = "Stayed strictly within your monthly total budget limit!"
            )
        )
        for (achievement in initialList) {
            expenseDao.insertAchievement(achievement)
        }
    }
}
