package com.m.netkhodro.feature.expenses.data

import com.m.netkhodro.core.database.ExpenseDao
import com.m.netkhodro.core.database.ExpenseEntity
import com.m.netkhodro.core.database.OdometerDao
import com.m.netkhodro.core.database.OdometerRecordEntity
import com.m.netkhodro.core.database.VehicleDao
import com.m.netkhodro.core.domain.model.ExpenseCategories
import com.m.netkhodro.core.domain.model.OdometerSources
import com.m.netkhodro.core.sync.EntityType
import com.m.netkhodro.core.sync.SyncManager
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class ExpenseInput(
    val vehicleId: String,
    val title: String,
    val amount: Long,
    val date: Long,
    val category: String,
    val odometer: Long? = null,
    val description: String = "",
    val seller: String = "",
    val workshop: String = "",
    val invoiceUri: String? = null,
    val paymentMethod: String = ""
)

@Singleton
class ExpenseRepository @Inject constructor(
    private val expenseDao: ExpenseDao,
    private val odometerDao: OdometerDao,
    private val vehicleDao: VehicleDao,
    private val syncManager: SyncManager,
    private val json: Json
) {
    fun observeExpenses(vehicleId: String): Flow<List<ExpenseEntity>> = expenseDao.observeByVehicle(vehicleId)
    fun observeExpense(id: String): Flow<ExpenseEntity?> = expenseDao.observeById(id)

    suspend fun addExpense(input: ExpenseInput): String {
        val now = System.currentTimeMillis()
        val expense = ExpenseEntity(
            id = UUID.randomUUID().toString(),
            vehicleId = input.vehicleId,
            title = input.title.trim(),
            amount = input.amount,
            date = input.date,
            category = input.category,
            odometer = input.odometer,
            description = input.description,
            seller = input.seller,
            workshop = input.workshop,
            invoiceUri = input.invoiceUri,
            paymentMethod = input.paymentMethod,
            createdAt = now,
            updatedAt = now,
            syncStatus = syncManager.newEntitySyncStatus()
        )
        expenseDao.upsert(expense)
        syncManager.enqueueUpsert(EntityType.EXPENSE, expense.id, json.encodeToString(expense))

        // If the user entered an odometer while recording an expense, also keep it in odometer history.
        val km = input.odometer
        if (km != null && km > 0) {
            val vehicle = vehicleDao.getById(input.vehicleId)
            if (vehicle != null && km > vehicle.currentOdometer) {
                val updatedVehicle = vehicle.copy(
                    currentOdometer = km,
                    updatedAt = now,
                    syncStatus = syncManager.newEntitySyncStatus()
                )
                vehicleDao.upsert(updatedVehicle)
                syncManager.enqueueUpsert(EntityType.VEHICLE, updatedVehicle.id, json.encodeToString(updatedVehicle))
            }
            val odometerRecord = OdometerRecordEntity(
                id = UUID.randomUUID().toString(),
                vehicleId = input.vehicleId,
                value = km,
                date = input.date,
                source = if (input.category == ExpenseCategories.FUEL) OdometerSources.FUEL else OdometerSources.MANUAL,
                note = "ثبت همراه هزینه: ${input.title}",
                createdAt = now,
                updatedAt = now,
                syncStatus = syncManager.newEntitySyncStatus()
            )
            odometerDao.upsert(odometerRecord)
            syncManager.enqueueUpsert(EntityType.ODOMETER, odometerRecord.id, json.encodeToString(odometerRecord))
        }
        return expense.id
    }

    suspend fun updateExpense(expense: ExpenseEntity) {
        val updated = expense.copy(updatedAt = System.currentTimeMillis(), syncStatus = syncManager.newEntitySyncStatus())
        expenseDao.upsert(updated)
        syncManager.enqueueUpsert(EntityType.EXPENSE, updated.id, json.encodeToString(updated))
    }

    suspend fun deleteExpense(expense: ExpenseEntity) {
        expenseDao.deleteById(expense.id)
        syncManager.enqueueDelete(EntityType.EXPENSE, expense.id)
    }
}
