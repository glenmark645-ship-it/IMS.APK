package com.example.data

import org.json.JSONArray
import org.json.JSONObject

object SyncPayloadCodec {
    fun encode(payload: SyncPayload): String {
        val root = JSONObject()
        root.put("exportedAt", payload.exportedAt)

        val accountsArr = JSONArray()
        for (acc in payload.accounts) {
            accountsArr.put(
                JSONObject().apply {
                    put("id", acc.id)
                    put("defaultName", acc.defaultName)
                    put("name", acc.name)
                    put("role", acc.role)
                    put("password", acc.password)
                    put("photo", acc.photoBase64)
                    put("updatedAt", acc.updatedAt)
                },
            )
        }
        root.put("accounts", accountsArr)

        val materialsArr = JSONArray()
        for (mat in payload.materials) {
            materialsArr.put(
                JSONObject().apply {
                    put("id", mat.id)
                    put("code", mat.code)
                    put("name", mat.name)
                    put("unit", mat.unit)
                    put("stock", mat.stock)
                    put("photo", mat.photoBase64)
                    put("updatedAt", mat.updatedAt)
                },
            )
        }
        root.put("materials", materialsArr)

        val logsArr = JSONArray()
        for (log in payload.logs) {
            logsArr.put(
                JSONObject().apply {
                    put("id", log.id)
                    put("timestamp", log.timestamp)
                    put("epochMillis", log.epochMillis)
                    put("type", log.type)
                    put("code", log.code)
                    put("name", log.name)
                    put("qty", log.qty)
                    put("unit", log.unit)
                    put("balance", log.balance)
                    put("user", log.user)
                },
            )
        }
        root.put("logs", logsArr)

        return root.toString()
    }

    fun decode(jsonStr: String): Result<SyncPayload> = runCatching {
        val root = JSONObject(jsonStr)
        val exportedAt = root.optLong("exportedAt", System.currentTimeMillis())

        val accounts = mutableListOf<AccountEntity>()
        val accountsArr = root.optJSONArray("accounts")
        if (accountsArr != null) {
            for (i in 0 until accountsArr.length()) {
                val obj = accountsArr.getJSONObject(i)
                val id = obj.getString("id")
                val role = obj.optString("role", if (id == "admin") AccountRole.ADMIN else AccountRole.STAFF)
                val name = obj.optString("name", id)
                accounts.add(
                    AccountEntity(
                        id = id,
                        defaultName = obj.optString("defaultName", name),
                        name = name,
                        role = role,
                        password = obj.optString("password", if (role == AccountRole.ADMIN) "admin1234" else "1234"),
                        photoBase64 = cleanPhotoValue(obj.optString("photo", obj.optString("photoBase64", ""))),
                        updatedAt = obj.optLong("updatedAt", exportedAt),
                    ),
                )
            }
        }

        val materials = mutableListOf<MaterialEntity>()
        val materialsArr = root.getJSONArray("materials")
        for (i in 0 until materialsArr.length()) {
            val obj = materialsArr.getJSONObject(i)
            materials.add(
                MaterialEntity(
                    id = obj.optString("id", "mat_${System.currentTimeMillis()}_$i"),
                    code = obj.getString("code"),
                    name = obj.getString("name"),
                    unit = obj.optString("unit", "pcs").ifBlank { "pcs" },
                    stock = obj.optInt("stock", 0).coerceAtLeast(0),
                    photoBase64 = cleanPhotoValue(obj.optString("photo", obj.optString("photoBase64", ""))),
                    updatedAt = obj.optLong("updatedAt", exportedAt),
                ),
            )
        }

        val logs = mutableListOf<InventoryLogEntity>()
        val logsArr = root.optJSONArray("logs")
        if (logsArr != null) {
            for (i in 0 until logsArr.length()) {
                val obj = logsArr.getJSONObject(i)
                logs.add(
                    InventoryLogEntity(
                        id = obj.optString("id", "log_${System.currentTimeMillis()}_$i"),
                        timestamp = obj.optString("timestamp", ""),
                        epochMillis = obj.optLong("epochMillis", exportedAt - i),
                        type = obj.optString("type", TransactionType.IN),
                        code = obj.optString("code", ""),
                        name = obj.optString("name", ""),
                        qty = obj.optInt("qty", 0),
                        unit = obj.optString("unit", "pcs"),
                        balance = obj.optInt("balance", 0),
                        user = obj.optString("user", ""),
                    ),
                )
            }
        }

        SyncPayload(
            accounts = accounts,
            materials = materials,
            logs = logs,
            exportedAt = exportedAt,
        )
    }

    private fun cleanPhotoValue(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.startsWith("data:image/svg+xml")) return ""
        val commaIndex = trimmed.indexOf(",")
        return if (trimmed.startsWith("data:image/") && commaIndex != -1) {
            trimmed.substring(commaIndex + 1)
        } else {
            trimmed
        }
    }
}
