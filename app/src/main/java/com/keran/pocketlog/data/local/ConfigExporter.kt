package com.keran.pocketlog.data.local

import android.util.Base64
import com.keran.pocketlog.data.model.Account
import com.keran.pocketlog.data.model.AppConfig
import org.json.JSONArray
import org.json.JSONObject

class ConfigExporter {
    fun exportToDeeplink(accounts: List<Account>, config: AppConfig): String {
        val json = JSONObject()

        json.put("offset_range", config.offsetRange)

        val accountsArray = JSONArray()
        accounts.forEach { account ->
            val accountJson = JSONObject()
            accountJson.put("username", account.username)
            accountJson.put("password", account.password)
            accountJson.put("note", account.note)

            val addressJson = JSONObject()
            addressJson.put("sf", account.address.sf)
            addressJson.put("shi", account.address.shi)
            addressJson.put("xian", account.address.xian)
            addressJson.put("xxdz", account.address.xxdz)
            accountJson.put("address", addressJson)

            accountJson.put("latitude", account.latitude)
            accountJson.put("longitude", account.longitude)

            accountsArray.put(accountJson)
        }
        json.put("accounts", accountsArray)

        val jsonString = json.toString()
        val base64 = Base64.encodeToString(jsonString.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP)

        return "pocketlog://import?data=$base64"
    }

    fun parseDeeplink(deeplink: String): Pair<Double, List<Account>> {
        val uri = android.net.Uri.parse(deeplink)
        val base64Data = uri.getQueryParameter("data")
            ?: throw IllegalArgumentException("Invalid deeplink: missing data parameter")

        val jsonString = String(Base64.decode(base64Data, Base64.URL_SAFE or Base64.NO_WRAP))
        val json = JSONObject(jsonString)

        val offsetRange = json.getDouble("offset_range")

        val accountsArray = json.getJSONArray("accounts")
        val accounts = mutableListOf<Account>()

        for (i in 0 until accountsArray.length()) {
            val accountJson = accountsArray.getJSONObject(i)
            val addressJson = accountJson.getJSONObject("address")

            val account = Account(
                username = accountJson.getString("username"),
                password = accountJson.getString("password"),
                note = accountJson.optString("note", ""),
                address = com.keran.pocketlog.data.model.Address(
                    sf = addressJson.getString("sf"),
                    shi = addressJson.getString("shi"),
                    xian = addressJson.getString("xian"),
                    xxdz = addressJson.getString("xxdz")
                ),
                latitude = accountJson.getDouble("latitude"),
                longitude = accountJson.getDouble("longitude")
            )
            accounts.add(account)
        }

        return offsetRange to accounts
    }
}
