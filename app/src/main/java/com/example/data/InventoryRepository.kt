package com.example.data

import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class InventoryRepository(private val dao: InventoryDao) {
    val accountsFlow: Flow<List<AccountEntity>> = dao.observeAccounts()
    val materialsFlow: Flow<List<MaterialEntity>> = dao.observeMaterials()
    val logsFlow: Flow<List<InventoryLogEntity>> = dao.observeLogs()

    private val timestampFormat = SimpleDateFormat("MM/dd/yyyy, hh:mm:ss a", Locale.US)

    suspend fun ensureSeeded() {
        if (dao.countAccounts() == 0) {
            dao.insertAccounts(defaultAccounts())
            val existingMats = dao.getAllMaterials()
            if (existingMats.isEmpty()) {
                dao.insertMaterials(defaultMaterials())
            }
        }
    }

    suspend fun getAccountById(id: String): AccountEntity? = dao.getAccountById(id)

    suspend fun recordStockTransaction(
        materialId: String,
        type: String,
        quantity: Int,
        actor: AccountEntity,
    ): TransactionResult {
        if (quantity <= 0) {
            return TransactionResult.Error("Ilagay ang tamang bilang (1 o higit pa).")
        }
        val mat = dao.getMaterialById(materialId)
            ?: return TransactionResult.Error("Pumili muna ng material.")
        if (type == TransactionType.OUT && mat.stock < quantity) {
            return TransactionResult.Error(
                "Kulang ang stock! Kasalukuyang stock ay ${mat.stock} ${mat.unit} lamang.",
            )
        }
        val newStock = if (type == TransactionType.IN) mat.stock + quantity else mat.stock - quantity
        val now = System.currentTimeMillis()
        dao.updateMaterial(mat.copy(stock = newStock, updatedAt = now))
        dao.insertLog(
            InventoryLogEntity(
                id = "log_$now",
                timestamp = formatTimestamp(now),
                epochMillis = now,
                type = type,
                code = mat.code,
                name = mat.name,
                qty = quantity,
                unit = mat.unit,
                balance = newStock,
                user = actor.name,
            ),
        )
        return TransactionResult.Success(
            message = "Matagumpay ang STOCK $type: $quantity ${mat.unit} ng ${mat.name}",
            updatedStock = newStock,
        )
    }

    suspend fun addMaterial(
        code: String,
        name: String,
        unit: String,
        initialStock: Int,
        photoBase64: String,
    ): TransactionResult {
        val cleanCode = code.trim()
        val cleanName = name.trim()
        val cleanUnit = unit.trim().ifBlank { "pcs" }
        val safeStock = initialStock.coerceAtLeast(0)

        if (cleanCode.isEmpty() || cleanName.isEmpty()) {
            return TransactionResult.Error("Ilagay ang Material Code at Pangalan ng Material.")
        }
        if (dao.getMaterialByCode(cleanCode) != null) {
            return TransactionResult.Error("Mayroon nang ganyang Material Code.")
        }
        val now = System.currentTimeMillis()
        dao.insertMaterial(
            MaterialEntity(
                id = "mat_$now",
                code = cleanCode,
                name = cleanName,
                unit = cleanUnit,
                stock = safeStock,
                photoBase64 = photoBase64,
                updatedAt = now,
            ),
        )
        return TransactionResult.Success("Naidagdag na ang material sa listahan!", safeStock)
    }

    suspend fun updateMaterial(
        id: String,
        code: String,
        name: String,
        unit: String,
        stock: Int,
        photoBase64: String,
    ): TransactionResult {
        val existing = dao.getMaterialById(id)
            ?: return TransactionResult.Error("Hindi nakita ang material.")
        val cleanCode = code.trim()
        val cleanName = name.trim()
        val cleanUnit = unit.trim().ifBlank { "pcs" }
        val safeStock = stock.coerceAtLeast(0)

        if (cleanCode.isEmpty() || cleanName.isEmpty()) {
            return TransactionResult.Error("Kinakailangan ang Code at Pangalan.")
        }
        val duplicate = dao.getMaterialByCode(cleanCode)
        if (duplicate != null && duplicate.id != id) {
            return TransactionResult.Error("Mayroon nang ibang material na may code na $cleanCode.")
        }
        dao.updateMaterial(
            existing.copy(
                code = cleanCode,
                name = cleanName,
                unit = cleanUnit,
                stock = safeStock,
                photoBase64 = photoBase64,
                updatedAt = System.currentTimeMillis(),
            ),
        )
        return TransactionResult.Success("Na-save na ang pagbabago sa material!", safeStock)
    }

    suspend fun deleteMaterial(id: String) {
        dao.deleteMaterialById(id)
    }

    suspend fun updateAccountPhoto(accountId: String, photoBase64: String): AccountEntity? {
        val existing = dao.getAccountById(accountId) ?: return null
        val updated = existing.copy(photoBase64 = photoBase64, updatedAt = System.currentTimeMillis())
        dao.updateAccount(updated)
        return updated
    }

    suspend fun updateAccountCredentials(
        accountId: String,
        newName: String,
        newPassword: String,
    ): Result<AccountEntity> {
        val cleanName = newName.trim()
        val cleanPass = newPassword.trim()
        if (cleanName.isEmpty() || cleanPass.isEmpty()) {
            return Result.failure(IllegalArgumentException("Hindi maaaring walang laman ang pangalan o password."))
        }
        val existing = dao.getAccountById(accountId)
            ?: return Result.failure(IllegalStateException("Hindi nakita ang account."))
        val updated = existing.copy(
            name = cleanName,
            password = cleanPass,
            updatedAt = System.currentTimeMillis(),
        )
        dao.updateAccount(updated)
        return Result.success(updated)
    }

    suspend fun resetSingleAccount(accountId: String): AccountEntity? {
        val existing = dao.getAccountById(accountId) ?: return null
        val defaultPass = if (existing.role == AccountRole.ADMIN) "admin1234" else "1234"
        val updated = existing.copy(
            name = existing.defaultName,
            password = defaultPass,
            updatedAt = System.currentTimeMillis(),
        )
        dao.updateAccount(updated)
        return updated
    }

    suspend fun resetAllAccounts() {
        val now = System.currentTimeMillis()
        val reset = dao.getAllAccounts().map { acc ->
            acc.copy(
                name = acc.defaultName,
                password = if (acc.role == AccountRole.ADMIN) "admin1234" else "1234",
                updatedAt = now,
            )
        }
        dao.insertAccounts(reset)
    }

    suspend fun exportPayload(): SyncPayload {
        return SyncPayload(
            accounts = dao.getAllAccounts(),
            materials = dao.getAllMaterials(),
            logs = dao.getAllLogs(),
            exportedAt = System.currentTimeMillis(),
        )
    }

    suspend fun importPayload(payload: SyncPayload) {
        dao.replaceAllData(payload)
    }

    private fun formatTimestamp(epochMillis: Long): String = timestampFormat.format(Date(epochMillis))

    companion object {
        fun defaultAccounts(): List<AccountEntity> {
            val now = System.currentTimeMillis()
            val list = mutableListOf(
                AccountEntity(
                    id = "admin",
                    defaultName = "Administration",
                    name = "Administration",
                    role = AccountRole.ADMIN,
                    password = "admin1234",
                    updatedAt = now,
                ),
            )
            for (i in 1..10) {
                list.add(
                    AccountEntity(
                        id = "staff_$i",
                        defaultName = "Staff $i",
                        name = "Staff $i",
                        role = AccountRole.STAFF,
                        password = "1234",
                        updatedAt = now,
                    ),
                )
            }
            return list
        }

        fun defaultMaterials(): List<MaterialEntity> {
            val now = System.currentTimeMillis()
            return listOf(
                MaterialEntity(
                    id = "m1",
                    code = "MAT-001",
                    name = "PVC Pipe 1/2 inch",
                    unit = "pcs",
                    stock = 25,
                    updatedAt = now,
                ),
                MaterialEntity(
                    id = "m2",
                    code = "MAT-002",
                    name = "Electrical Tape Black",
                    unit = "roll",
                    stock = 40,
                    updatedAt = now,
                ),
            )
        }
    }
}
