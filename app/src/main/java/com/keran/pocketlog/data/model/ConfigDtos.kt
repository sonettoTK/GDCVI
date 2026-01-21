package com.keran.pocketlog.data.model

data class YamlConfig(
    var offset_range: Double = 0.0,
    var accounts: List<YamlAccount> = emptyList()
)

data class YamlAccount(
    var username: String = "",
    var password: String = "",
    var address: YamlAddress = YamlAddress(),
    var latitude: Double = 0.0,
    var longitude: Double = 0.0
)

data class YamlAddress(
    var sf: String = "",
    var shi: String = "",
    var xian: String = "",
    var xxdz: String = ""
)
