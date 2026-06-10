package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val amount: Double,
    val category: String, // e.g., "Food", "Entertainment", "Books/Campus", "Transport", "Subscriptions", "Emergency", "Other"
    val date: Long,
    val note: String = "",
    val splitWith: String = "", // Comma-separated list of friend names if split
    val isSplit: Boolean = false
)

@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val category: String, // "OVERALL" or specific category
    val amountLimit: Double,
    val monthYear: String // e.g., "06-2026"
)

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val targetAmount: Double,
    val currentAmount: Double,
    val deadline: Long
)

@Entity(tableName = "subscriptions")
data class SubscriptionEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val amount: Double,
    val billingDate: Long, // next payment timestamp
    val recurrence: String, // "Monthly" or "Yearly"
    val isAutoPay: Boolean = false
)

@Entity(tableName = "bill_splits")
data class FriendBillSplitEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val totalAmount: Double,
    val participants: String, // Comma-separated friends names
    val paidBy: String = "Me", // "Me" or a friend's name
    val isSettled: Boolean = false,
    val date: Long
)

@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val typeKey: String, // UNIQUE per achievement type
    val title: String,
    val description: String,
    val isUnlocked: Boolean = false,
    val unlockedAt: Long = 0L
)

@Dao
interface ExpenseDao {
    // Expenses
    @Query("SELECT * FROM expenses ORDER BY date DESC")
    fun getAllExpensesFlow(): Flow<List<ExpenseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity): Long

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteExpenseById(id: Int)

    // Budgets
    @Query("SELECT * FROM budgets WHERE monthYear = :monthYear")
    fun getBudgetsForMonthFlow(monthYear: String): Flow<List<BudgetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudget(budget: BudgetEntity)

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun deleteBudgetById(id: Int)

    // Savings Goals
    @Query("SELECT * FROM savings_goals ORDER BY deadline ASC")
    fun getAllSavingsGoalsFlow(): Flow<List<SavingsGoalEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSavingsGoal(goal: SavingsGoalEntity)

    @Query("UPDATE savings_goals SET currentAmount = :currentAmount WHERE id = :id")
    suspend fun updateSavingsProgress(id: Int, currentAmount: Double)

    @Query("DELETE FROM savings_goals WHERE id = :id")
    suspend fun deleteSavingsGoalById(id: Int)

    // Subscriptions
    @Query("SELECT * FROM subscriptions ORDER BY billingDate ASC")
    fun getAllSubscriptionsFlow(): Flow<List<SubscriptionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubscription(subscription: SubscriptionEntity)

    @Query("DELETE FROM subscriptions WHERE id = :id")
    suspend fun deleteSubscriptionById(id: Int)

    // Friend Bill Splits
    @Query("SELECT * FROM bill_splits ORDER BY date DESC")
    fun getAllBillSplitsFlow(): Flow<List<FriendBillSplitEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBillSplit(billSplit: FriendBillSplitEntity)

    @Query("UPDATE bill_splits SET isSettled = :isSettled WHERE id = :id")
    suspend fun updateBillSplitSettleStatus(id: Int, isSettled: Boolean)

    @Query("DELETE FROM bill_splits WHERE id = :id")
    suspend fun deleteBillSplitById(id: Int)

    // Achievements
    @Query("SELECT * FROM achievements")
    fun getAllAchievementsFlow(): Flow<List<AchievementEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAchievement(achievement: AchievementEntity)

    @Query("UPDATE achievements SET isUnlocked = 1, unlockedAt = :unlockedAt WHERE typeKey = :typeKey AND isUnlocked = 0")
    suspend fun unlockAchievement(typeKey: String, unlockedAt: Long)
}

@Database(
    entities = [
        ExpenseEntity::class,
        BudgetEntity::class,
        SavingsGoalEntity::class,
        SubscriptionEntity::class,
        FriendBillSplitEntity::class,
        AchievementEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ExpenseDatabase : RoomDatabase() {
    abstract fun expenseDao(): ExpenseDao
}
