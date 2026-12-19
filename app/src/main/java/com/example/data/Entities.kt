package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

object AccountRole {
    const val ADMIN = "admin"
    const val STAFF = "staff"
}

object TransactionType {
    const val IN = "IN"
    const val OUT = "OUT"
}

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey val id: String,
    val defaultName: String,
    val name: String,
    val role: String,
    val password: String,
    val photoBase64: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val isAdmin: Boolean get() = role == AccountRole.ADMIN
    val initials: String
        get() = when {
            id == "admin" -> "AD"
            id.startsWith("staff_") -> "S${id.removePrefix("staff_")}"
            else -> name.take(2).uppercase()
        }
}

@Entity(
    tableName = "materials",
    indices = [Index(value = ["code"], unique = true)],
)
data class MaterialEntity(
    @PrimaryKey val id: String,
    val code: String,
    val name: String,
    val unit: String,
    val stock: Int,
    val photoBase64: String = "",
    val updatedAt: Long = System.currentTimeMillis(),
) {
    val isLowStock: Boolean get() = stock <= 5
}

@Entity(tableName = "inventory_logs")
data class InventoryLogEntity(
    @PrimaryKey val id: String,
    val timestamp: String,
    val epochMillis: Long,
    val type: String,
    val code: String,
    val name: String,
    val qty: Int,
    val unit: String,
    val balance: Int,
    val user: String,
)

data class SyncPayload(
    val accounts: List<AccountEntity>,
    val materials: List<MaterialEntity>,
    val logs: List<InventoryLogEntity>,
    val exportedAt: Long = System.currentTimeMillis(),
)

sealed interface TransactionResult {
    data class Success(val message: String, val updatedStock: Int) : TransactionResult
    data class Error(val message: String) : TransactionResult
}
