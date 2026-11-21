package com.ledgerai.personal

import android.app.Application
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.room.*
import androidx.work.*
import kotlinx.coroutines.flow.Flow
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.security.KeyStore
import java.security.SecureRandom
import java.time.LocalDate
import java.util.UUID
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

fun uid()=UUID.randomUUID().toString()
@Entity(tableName="accounts") data class Account(@PrimaryKey val id:String=uid(),val name:String="",val type:String="Bank",val opening:Long=0,val included:Boolean=true,@ColumnInfo(defaultValue="''") val provider:String="",@ColumnInfo(defaultValue="0") val creditLimit:Long=0,@ColumnInfo(defaultValue="'Credit card'") val loanKind:String="Credit card",@ColumnInfo(defaultValue="0") val statementDay:Int=0,@ColumnInfo(defaultValue="0") val dueDay:Int=0,@ColumnInfo(defaultValue="0") val monthlyInterest:Long=0,@ColumnInfo(defaultValue="0") val interestTaxBps:Int=0,@ColumnInfo(defaultValue="0") val adminFee:Long=0,@ColumnInfo(defaultValue="0") val cardFee:Long=0,@ColumnInfo(defaultValue="0") val monthlyEnabled:Boolean=false,@ColumnInfo(defaultValue="''") val nextPosting:String="",@ColumnInfo(defaultValue="1") val postingDay:Int=1,@ColumnInfo(defaultValue="'0'") val annualRate:String="0",@ColumnInfo(defaultValue="''") val interestStart:String="",@ColumnInfo(defaultValue="'Legacy fixed'") val interestMode:String="Legacy fixed",@ColumnInfo(defaultValue="''") val icon:String="")
@Entity(tableName="entries",indices=[Index("date"),Index("account"),Index("category")])
data class Entry(@PrimaryKey val id:String=uid(),val type:String="Expense",val amount:Long=0,val account:String="",val destination:String="",val date:String=LocalDate.now().toString(),val merchant:String="",val category:String="Other",val note:String="",val splits:String="",val method:String="manual",val billId:String="",val deleted:Boolean=false,val created:Long=System.currentTimeMillis(),@ColumnInfo(defaultValue="''") val goalId:String="",@ColumnInfo(defaultValue="0") val transferFee:Long=0)
@Entity(tableName="budgets") data class Budget(@PrimaryKey val id:String=uid(),val category:String="",val amount:Long=0,val month:String=java.time.YearMonth.now().toString(),val rollover:Boolean=false,@ColumnInfo(defaultValue="0") val adjustment:Long=0)
@Entity(tableName="goals") data class Goal(@PrimaryKey val id:String=uid(),val name:String="",val target:Long=0,val saved:Long=0,val due:String=LocalDate.now().plusYears(1).toString(),@ColumnInfo(defaultValue="''") val account:String="")
@Entity(tableName="bills") data class Bill(@PrimaryKey val id:String=uid(),val name:String="",val amount:Long=0,val account:String="",val category:String="Utilities & Bills",val due:String=LocalDate.now().toString(),val recurrence:String="Monthly",val status:String="Active",val anchor:Int=LocalDate.now().dayOfMonth,@ColumnInfo(defaultValue="''") val loanAccount:String="",@ColumnInfo(defaultValue="''") val plan:String="",@ColumnInfo(defaultValue="''") val installmentId:String="",@ColumnInfo(defaultValue="0") val principalAmount:Long=0,@ColumnInfo(defaultValue="0") val interestAmount:Long=0,@ColumnInfo(defaultValue="0") val feeAmount:Long=0,@ColumnInfo(defaultValue="''") val templateId:String="",@ColumnInfo(defaultValue="0") val manuallyAdjusted:Boolean=false)
@Entity(tableName="rules") data class Rule(@PrimaryKey val id:String=uid(),val contains:String="",val category:String="Other")
@Entity(tableName="categories") data class Category(@PrimaryKey val name:String,@ColumnInfo(defaultValue="'Expense'") val group:String="Expense",@ColumnInfo(defaultValue="0") val archived:Boolean=false,@ColumnInfo(defaultValue="''") val replacement:String="",@ColumnInfo(defaultValue="''") val icon:String="",@ColumnInfo(defaultValue="''") val key:String=CategoryKey.legacy(name))
@Entity(tableName="allocations") data class Allocation(@PrimaryKey val id:String=uid(),val source:String="",val destination:String="",val amount:Long=0,val date:String=LocalDate.now().toString())

@Entity(tableName="installments") data class InstallmentPlan(@PrimaryKey val id:String=uid(),val name:String="",val loanAccount:String="",val counterparty:String="",val sourceAccount:String="",val principal:Long=0,val interest:Long=0,val months:Int=3,val firstDue:String=LocalDate.now().plusMonths(1).toString(),val createdDate:String=LocalDate.now().toString(),val originEntry:String="",@ColumnInfo(defaultValue="'Fixed interest'") val interestMethod:String="Fixed interest",@ColumnInfo(defaultValue="'0'") val monthlyRate:String="0",@ColumnInfo(defaultValue="''") val statementDate:String="",@ColumnInfo(defaultValue="''") val calculatedSchedule:String="",@ColumnInfo(defaultValue="1") val scheduleVersion:Int=1,@ColumnInfo(defaultValue="'Active'") val status:String="Active")

@Entity(tableName="bill_templates") data class BillTemplate(@PrimaryKey val id:String,val payload:String)
@Entity(tableName="schedule_history") data class ScheduleHistory(@PrimaryKey val id:String,val planId:String,val version:Int,val payload:String)

@Entity(tableName="pending_rewards") data class PendingReward(@PrimaryKey val id:String=uid(),val entryId:String,val merchant:String,val amount:Long,val status:String="Pending",val receivedEntry:String="")

@Dao interface LedgerDao {
    @Query("SELECT * FROM pending_rewards") fun rewards():Flow<List<PendingReward>>
    @Query("SELECT * FROM pending_rewards") suspend fun currentRewards():List<PendingReward>
    @Upsert suspend fun put(value:PendingReward)
    @Query("DELETE FROM pending_rewards WHERE entryId=:id") suspend fun removeRewards(id:String)
    @Query("DELETE FROM bills WHERE id=:id") suspend fun removeBill(id:String)
    @Query("DELETE FROM entries WHERE id=:id") suspend fun removeEntryPermanently(id:String)
    @Query("DELETE FROM installments WHERE id=:id") suspend fun removeInstallment(id:String)
    @Query("DELETE FROM schedule_history WHERE planId=:planId") suspend fun removePlanHistory(planId:String)
    @Query("SELECT * FROM entries") suspend fun allEntries():List<Entry>
    @Query("SELECT * FROM accounts") suspend fun allAccounts():List<Account>
    @Query("SELECT * FROM budgets") suspend fun allBudgets():List<Budget>
    @Query("SELECT * FROM goals") suspend fun allGoals():List<Goal>
    @Query("SELECT * FROM bills") suspend fun allBills():List<Bill>
    @Query("SELECT * FROM rules") suspend fun allRules():List<Rule>
    @Query("SELECT * FROM categories") suspend fun allCategories():List<Category>
    @Query("SELECT * FROM allocations") suspend fun allAllocations():List<Allocation>
    @Query("SELECT * FROM installments") suspend fun allInstallments():List<InstallmentPlan>
    @Query("SELECT * FROM rules ORDER BY rowid") suspend fun currentRules():List<Rule>
    @Query("SELECT * FROM bill_templates") suspend fun currentTemplates():List<BillTemplate>
    @Query("SELECT * FROM bill_templates") fun templates():Flow<List<BillTemplate>>
    @Query("SELECT * FROM schedule_history") fun histories():Flow<List<ScheduleHistory>>
    @Query("SELECT * FROM schedule_history") suspend fun currentHistories():List<ScheduleHistory>
    @Upsert suspend fun put(value:BillTemplate)
    @Upsert suspend fun put(value:ScheduleHistory)
    @Query("SELECT * FROM categories") suspend fun currentCategories():List<Category>
    @Query("DELETE FROM categories WHERE name=:name") suspend fun removeCategory(name:String)

    @Query("SELECT * FROM installments ORDER BY createdDate DESC") fun installments():Flow<List<InstallmentPlan>>
    @Query("SELECT * FROM installments") suspend fun currentInstallments():List<InstallmentPlan>
    @Query("SELECT * FROM bills") suspend fun currentBills():List<Bill>
    @Query("SELECT * FROM entries WHERE id=:id") suspend fun entry(id:String):Entry?
    @Upsert suspend fun put(value:InstallmentPlan)
    @Query("SELECT * FROM accounts") suspend fun currentAccounts():List<Account>
    @Query("SELECT * FROM accounts ORDER BY name") fun accounts():Flow<List<Account>>
    @Query("SELECT * FROM entries WHERE deleted=0 ORDER BY date DESC, created DESC") fun entries():Flow<List<Entry>>
    @Query("SELECT * FROM budgets") suspend fun currentBudgets():List<Budget>
    @Query("SELECT * FROM budgets ORDER BY category") fun budgets():Flow<List<Budget>>
    @Query("SELECT * FROM goals ORDER BY name") fun goals():Flow<List<Goal>>
    @Query("SELECT * FROM goals ORDER BY name") suspend fun currentGoals():List<Goal>
    @Query("SELECT * FROM bills ORDER BY due") fun bills():Flow<List<Bill>>
    @Query("SELECT * FROM rules ORDER BY rowid") fun rules():Flow<List<Rule>>
    @Query("SELECT * FROM categories WHERE archived=0 ORDER BY name") fun categories():Flow<List<Category>>
    @Query("SELECT * FROM categories ORDER BY name") fun categoryRecords():Flow<List<Category>>
    @Query("SELECT * FROM allocations ORDER BY date DESC") fun allocations():Flow<List<Allocation>>
    @Query("SELECT * FROM bills WHERE status='Active'") suspend fun activeBills():List<Bill>
    @Query("SELECT * FROM entries WHERE deleted=0 ORDER BY date DESC, created DESC") suspend fun currentEntries():List<Entry>
    @Query("SELECT * FROM bills WHERE id=:id") suspend fun bill(id:String):Bill?
    @Upsert suspend fun put(value:Account)
    @Upsert suspend fun put(value:Entry)
    @Upsert suspend fun put(value:Budget)
    @Upsert suspend fun put(value:Goal)
    @Upsert suspend fun put(value:Bill)
    @Upsert suspend fun put(value:Rule)
    @Upsert suspend fun put(value:Category)
    @Upsert suspend fun put(value:Allocation)
    @Delete suspend fun remove(value:Rule)
    @Delete suspend fun remove(value:Budget)
    @Delete suspend fun remove(value:Goal)
    @Query("UPDATE entries SET deleted=:deleted WHERE id=:id") suspend fun deleteEntry(id:String,deleted:Boolean)
}
@Database(entities=[Account::class,Entry::class,Budget::class,Goal::class,Bill::class,Rule::class,Category::class,Allocation::class,InstallmentPlan::class,BillTemplate::class,ScheduleHistory::class,PendingReward::class,StoredChatSession::class,StoredChatMessage::class,StoredActionDraft::class,StoredTaskContext::class,AgentStateMeta::class,FinancialCommit::class,MerchantAlias::class,BalanceAdjustment::class,CaptureCandidate::class,CaptureEvidence::class,CaptureBinding::class,CaptureRule::class,AppNotice::class,StoredBudgetPlan::class,MemoryRecord::class,MemoryToken::class,MemoryRevision::class,MemorySource::class,MemoryObservation::class],version=14,exportSchema=true)
abstract class LedgerDatabase:RoomDatabase() { abstract fun ledger():LedgerDao; abstract fun agentState():AgentStateDao; abstract fun capture():CaptureDao; abstract fun memory():MemoryDao; abstract fun budgetPlans():BudgetPlanDao }

object Vault {
    @Synchronized fun key(context:Context):ByteArray {
        val store=KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val alias="ledger_database_wrapper_v1"
        if(!store.containsAlias(alias)) KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias,KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
            generateKey()
        }
        val secret=store.getKey(alias,null) as SecretKey
        val prefs=context.getSharedPreferences("vault",Context.MODE_PRIVATE)
        val cipher=Cipher.getInstance("AES/GCM/NoPadding")
        val saved=prefs.getString("wrapped",null)
        if(saved!=null) {
            val data=Base64.decode(saved,Base64.NO_WRAP)
            cipher.init(Cipher.DECRYPT_MODE,secret,GCMParameterSpec(128,data.copyOfRange(0,12)))
            return cipher.doFinal(data.copyOfRange(12,data.size))
        }
        val raw=ByteArray(32).also { SecureRandom().nextBytes(it) }
        cipher.init(Cipher.ENCRYPT_MODE,secret)
        check(prefs.edit().putString("wrapped",Base64.encodeToString(cipher.iv+cipher.doFinal(raw),Base64.NO_WRAP)).commit())
        return raw
    }
}

class LedgerApplication:Application() {
    val db:LedgerDatabase by lazy {
        System.loadLibrary("sqlcipher")
        Room.databaseBuilder(this,LedgerDatabase::class.java,"ledger.db")
            .openHelperFactory(SupportOpenHelperFactory(Vault.key(this))).addMigrations(object:androidx.room.migration.Migration(1,2) {
                override fun migrate(db:androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE accounts ADD COLUMN provider TEXT NOT NULL DEFAULT ''")
                    db.execSQL("ALTER TABLE accounts ADD COLUMN creditLimit INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("ALTER TABLE accounts ADD COLUMN loanKind TEXT NOT NULL DEFAULT 'Credit card'")
                    db.execSQL("ALTER TABLE accounts ADD COLUMN statementDay INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("ALTER TABLE accounts ADD COLUMN dueDay INTEGER NOT NULL DEFAULT 0")
                    db.execSQL("ALTER TABLE entries ADD COLUMN goalId TEXT NOT NULL DEFAULT ''")
                    db.execSQL("ALTER TABLE bills ADD COLUMN loanAccount TEXT NOT NULL DEFAULT ''")
                }
            },object:androidx.room.migration.Migration(2,3) {
                override fun migrate(db:androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE goals ADD COLUMN account TEXT NOT NULL DEFAULT ''")
                    db.execSQL("ALTER TABLE bills ADD COLUMN plan TEXT NOT NULL DEFAULT ''")
                }
            },object:androidx.room.migration.Migration(3,4) {
                override fun migrate(db:androidx.sqlite.db.SupportSQLiteDatabase) {
                    db.execSQL("ALTER TABLE budgets ADD COLUMN adjustment INTEGER NOT NULL DEFAULT 0")
                }
            },object:androidx.room.migration.Migration(4,5) {
                override fun migrate(db:androidx.sqlite.db.SupportSQLiteDatabase) {
                    listOf("monthlyInterest INTEGER NOT NULL DEFAULT 0","interestTaxBps INTEGER NOT NULL DEFAULT 0","adminFee INTEGER NOT NULL DEFAULT 0","cardFee INTEGER NOT NULL DEFAULT 0","monthlyEnabled INTEGER NOT NULL DEFAULT 0","nextPosting TEXT NOT NULL DEFAULT ''","postingDay INTEGER NOT NULL DEFAULT 1").forEach {db.execSQL("ALTER TABLE accounts ADD COLUMN $it")}
                    listOf("installmentId TEXT NOT NULL DEFAULT ''","principalAmount INTEGER NOT NULL DEFAULT 0","interestAmount INTEGER NOT NULL DEFAULT 0").forEach {db.execSQL("ALTER TABLE bills ADD COLUMN $it")}
                    db.execSQL("CREATE TABLE IF NOT EXISTS installments (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, loanAccount TEXT NOT NULL, counterparty TEXT NOT NULL, sourceAccount TEXT NOT NULL, principal INTEGER NOT NULL, interest INTEGER NOT NULL, months INTEGER NOT NULL, firstDue TEXT NOT NULL, createdDate TEXT NOT NULL, originEntry TEXT NOT NULL)")
                }
            },Migration6,Migration7,Migration8,Migration9,Migration10,Migration11,Migration12,Migration13,Migration14).build()
    }
    override fun onCreate() { super.onCreate()
        UiCopy.initialize(this)
        SkillRegistry.initialize(this)
        TemporaryMedia.clean(this)
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(this)
        ReminderScheduler.sync(this)
        CaptureRecovery.enqueue(this)
        CaptureRecovery.rebind(this)
    }
}

val legacyCategories=listOf("Food & Dining","Groceries","Transportation","Housing","Utilities & Bills","Shopping","Lifestyle","Entertainment","Health & Wellness","Education","Work & Business","Travel","Family & Gifts","Subscriptions","Personal Care","Fees & Taxes","Debt Payments","Charity","Pets","Other","Salary","Allowance","Freelance","Bonus","Refund","Interest","Tax & Fees")

val defaultCategories=Taxonomy.defaults
