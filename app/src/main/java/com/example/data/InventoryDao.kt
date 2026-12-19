package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface InventoryDao {
    // --- Accounts ---
    @Query("SELECT * FROM accounts ORDER BY CASE WHEN role = 'admin' THEN 0 ELSE 1 END, LENGTH(id), id")
    fun observeAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts ORDER BY CASE WHEN role = 'admin' THEN 0 ELSE 1 END, LENGTH(id), id")
    suspend fun getAllAccounts(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getAccountById(id: String): AccountEntity?

    @Query("SELECT COUNT(*) FROM accounts")
    suspend fun countAccounts(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccounts(accounts: List<AccountEntity>)

    @Update
    suspend fun updateAccount(account: AccountEntity)

    @Query("DELETE FROM accounts")
    suspend fun clearAccounts()

    // --- Materials ---
    @Query("SELECT * FROM materials ORDER BY code ASC")
    fun observeMaterials(): Flow<List<MaterialEntity>>

    @Query("SELECT * FROM materials ORDER BY code ASC")
    suspend fun getAllMaterials(): List<MaterialEntity>

    @Query("SELECT * FROM materials WHERE id = :id LIMIT 1")
    suspend fun getMaterialById(id: String): MaterialEntity?

    @Query("SELECT * FROM materials WHERE LOWER(code) = LOWER(:code) LIMIT 1")
    suspend fun getMaterialByCode(code: String): MaterialEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMaterial(material: MaterialEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMaterials(materials: List<MaterialEntity>)

    @Update
    suspend fun updateMaterial(material: MaterialEntity)

    @Query("DELETE FROM materials WHERE id = :id")
    suspend fun deleteMaterialById(id: String)

    @Query("DELETE FROM materials")
    suspend fun clearMaterials()

    // --- Logs ---
    @Query("SELECT * FROM inventory_logs ORDER BY epochMillis DESC")
    fun observeLogs(): Flow<List<InventoryLogEntity>>

    @Query("SELECT * FROM inventory_logs ORDER BY epochMillis DESC")
    suspend fun getAllLogs(): List<InventoryLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: InventoryLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLogs(logs: List<InventoryLogEntity>)

    @Query("DELETE FROM inventory_logs")
    suspend fun clearLogs()

    // --- Atomic replace for Bluetooth Sync / JSON Import ---
    @Transaction
    suspend fun replaceAllData(payload: SyncPayload) {
        if (payload.accounts.isNotEmpty()) {
            clearAccounts()
            insertAccounts(payload.accounts)
        }
        clearMaterials()
        insertMaterials(payload.materials)
        clearLogs()
        insertLogs(payload.logs)
    }
}
