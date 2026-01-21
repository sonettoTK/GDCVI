package com.keran.pocketlog.data.local

import com.keran.pocketlog.data.model.Account
import com.keran.pocketlog.data.model.Address
import org.yaml.snakeyaml.Yaml
import java.io.InputStream

class ConfigImporter {
    fun parse(inputStream: InputStream): Pair<Double, List<Account>> {
        val yaml = Yaml()
        try {
            val data = yaml.load<Map<String, Any>>(inputStream) ?: return 0.0030 to emptyList()

            val offsetRange = (data["offset_range"] as? Number)?.toDouble() ?: 0.0030

            val accountsList = data["accounts"] as? List<Map<String, Any>> ?: emptyList()
            val accounts = accountsList.map { map ->
                val addressMap = map["address"] as? Map<String, String> ?: emptyMap()
                val address = Address(
                    sf = addressMap["sf"] ?: "",
                    shi = addressMap["shi"] ?: "",
                    xian = addressMap["xian"] ?: "",
                    xxdz = addressMap["xxdz"] ?: ""
                )

                Account(
                    username = map["username"] as? String ?: "",
                    password = map["password"] as? String ?: "",
                    address = address,
                    latitude = (map["latitude"] as? Number)?.toDouble() ?: 0.0,
                    longitude = (map["longitude"] as? Number)?.toDouble() ?: 0.0,
                    note = map["note"] as? String ?: ""
                )
            }

            return offsetRange to accounts
        } catch (e: Exception) {
            e.printStackTrace()
            throw IllegalArgumentException("配置文件格式错误: ${e.message}")
        }
    }
}
