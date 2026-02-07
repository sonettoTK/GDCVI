package com.keran.pocketlog.data.service

import com.keran.pocketlog.data.model.Account
import com.keran.pocketlog.data.model.LogEntry
import com.keran.pocketlog.data.model.LogType
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.io.IOException
import java.util.Random
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.cos
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.regex.Pattern

data class CheckInResult(
    val isSuccess: Boolean,
    val checkInCount: String = "0",
    val lastCheckInTime: String = "未知"
)

class CheckInService {

    private val indexUrl = "https://jw.gdcvi.edu.cn/sx/DL/Index/3"
    private val loginUrl = "https://jw.gdcvi.edu.cn/sx/M/Sh"
    private val homeUrl = "https://jw.gdcvi.edu.cn/sx/ZhuJMB010306/ByJwb/"
    private val captchaUrl = "https://jw.gdcvi.edu.cn/sx/N/N1"
    private val fullSignUrl = "https://jw.gdcvi.edu.cn/sx/XsDkl/BcCz/"

    private val userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

    fun sign_in(account: Account, offsetRange: Double, logger: Logger): CheckInResult {
        logger.log("==================================================")
        logger.log("正在处理账号: ${account.username}")

        // Create a fresh CookieJar for this session
        val cookieStore = HashMap<String, MutableMap<String, Cookie>>()
        val cookieJar = object : CookieJar {
            override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
                val hostCookies = cookieStore.getOrPut(url.host) { HashMap() }
                for (cookie in cookies) {
                    hostCookies[cookie.name] = cookie
                }
            }

            override fun loadForRequest(url: HttpUrl): List<Cookie> {
                return cookieStore[url.host]?.values?.toList() ?: ArrayList()
            }
        }

        val client = OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        try {
            // 1. Visit Login Page
            val request1 = Request.Builder()
                .url(indexUrl)
                .header("User-Agent", userAgent)
                .build()
            
            val response1 = client.newCall(request1).execute()
            response1.close()
            logger.log("✅ 已访问登录页面，建立会话")

            // 2. Get Captcha
            val captchaRequest = Request.Builder()
                .url(captchaUrl)
                .header("User-Agent", userAgent)
                .header("Referer", indexUrl)
                .build()

            val captchaResponse = client.newCall(captchaRequest).execute()
            val captchaHeaders = captchaResponse.headers
            captchaResponse.close()

            // Extract 'r' from Set-Cookie
            var captchaValue: String? = null
            
            val cookies = cookieStore["jw.gdcvi.edu.cn"]?.values?.toList() ?: emptyList()
            for (cookie in cookies) {
                if (cookie.name == "r") {
                    captchaValue = cookie.value
                    break
                }
            }
            
            if (captchaValue == null) {
                val setCookieHeaders = captchaHeaders.values("Set-Cookie")
                for (header in setCookieHeaders) {
                    if (header.contains("r=")) {
                        val parts = header.split(";")
                        for (part in parts) {
                            val p = part.trim()
                            if (p.startsWith("r=")) {
                                captchaValue = p.substringAfter("r=")
                                break
                            }
                        }
                    }
                }
            }

            if (captchaValue == null) {
                logger.log("❌ 获取验证码失败", LogType.ERROR)
                return CheckInResult(false)
            }
            logger.log("✅ 获取验证码成功: $captchaValue")

            // 3. Login
            val loginBody = FormBody.Builder()
                .add("yhm", account.username)
                .add("mm", account.password)
                .add("Nzm", captchaValue)
                .add("btnLogin", "登录")
                .build()

            val loginRequest = Request.Builder()
                .url(loginUrl)
                .post(loginBody)
                .header("User-Agent", userAgent)
                .build()

            val loginResponse = client.newCall(loginRequest).execute()
            loginResponse.close()
            
            // 4. Visit Home Page
            val homeRequest = Request.Builder()
                .url(homeUrl)
                .header("User-Agent", userAgent)
                .build()

            val homeResponse = client.newCall(homeRequest).execute()
            val homeHtml = homeResponse.body?.string() ?: ""
            homeResponse.close()

            val doc = Jsoup.parse(homeHtml)
            val bodyText = doc.text()
            
            if (!bodyText.contains("欢迎您")) {
                logger.log("❌ 登录失败，未找到欢迎信息", LogType.ERROR)
                return CheckInResult(false)
            }

            val welcomeText = doc.getElementsContainingText("欢迎您").lastOrNull()?.text() ?: "欢迎您"
            logger.log("✅ 登录成功: $welcomeText")

            // 5. Extract Hidden Fields
            var xtcsValue = ""
            var xtuValue = account.username
            var xtdmValue = "23827"

            val inputs = doc.select("input")
            for (input in inputs) {
                val name = input.attr("name")
                val id = input.id()
                val value = input.`val`()

                if (name == "Xtcs" || id == "Xtcs") {
                    xtcsValue = value
                    logger.log("✅ 提取 Xtcs: ${xtcsValue.take(50)}...")
                }
                if (name == "Xtu" || id == "Xtu") {
                    xtuValue = value
                    logger.log("✅ 提取 Xtu: $xtuValue")
                }
                if (name == "Xtdm" || id == "Xtdm") {
                    xtdmValue = value
                    logger.log("✅ 提取 Xtdm: $xtdmValue")
                }
            }

            // 6. Generate Jittered Coords
            val (jitteredLat, jitteredLng) = generateJitteredCoords(account.latitude, account.longitude, offsetRange)
            logger.log("✅ 生成抖动坐标: $jitteredLat, $jitteredLng")

            // 7. Full Sign In
            val signBody = FormBody.Builder()
                .add("Xtcs", xtcsValue)
                .add("Xtu", xtuValue)
                .add("Xtdm", xtdmValue)
                .add("latitude", jitteredLat.toString())
                .add("longitude", jitteredLng.toString())
                .add("sf", account.address.sf)
                .add("shi", account.address.shi)
                .add("xian", account.address.xian)
                .add("xxdz", account.address.xxdz)
                .build()

            val signRequest = Request.Builder()
                .url(fullSignUrl)
                .post(signBody)
                .header("User-Agent", userAgent)
                .header("X-Requested-With", "XMLHttpRequest")
                .header("Referer", homeUrl)
                .build()

            logger.log("正在发送签到请求...")
            val signResponse = client.newCall(signRequest).execute()
            val signResponseText = signResponse.body?.string() ?: ""
            signResponse.close()

            logger.log("签到响应: $signResponseText")

            if (signResponseText.contains("签到成功") || 
                signResponseText.contains("您今天已经打卡") || 
                signResponseText.contains("打卡成功")) {
                
                logger.log("✅ 签到成功！", LogType.SUCCESS)
                
                // Fetch stats
                logger.log("🔍 正在获取最新打卡信息...")
                var checkInCount = "未知"
                var lastCheckInTime = "未知"

                try {
                    val xsxxUrl = "https://jw.gdcvi.edu.cn/sx/StuXx/XsXx/${account.username}"
                    val xsxxBody = FormBody.Builder()
                        .add("Xtcs", xtcsValue)
                        .add("Xtdm", xtdmValue)
                        .add("Xtu", xtuValue)
                        .add("Xtsf", "xs")
                        .build()

                    val xsxxRequest = Request.Builder()
                        .url(xsxxUrl)
                        .post(xsxxBody)
                        .header("User-Agent", userAgent)
                        .header("X-Requested-With", "XMLHttpRequest")
                        .header("Referer", homeUrl)
                        .build()

                    val xsxxResponse = client.newCall(xsxxRequest).execute()
                    val xsxxHtml = xsxxResponse.body?.string() ?: ""
                    xsxxResponse.close()

                    val doc = Jsoup.parse(xsxxHtml)
                    val fullText = doc.text()

                    // 1. 提取打卡次数 - 使用更宽松的正则
                    val countRegex = "打卡签到\\s*[：:]\\s*(\\d+)\\s*次".toRegex()
                    countRegex.find(fullText)?.let {
                        checkInCount = it.groupValues[1]
                    }

                    // 2. 提取最近一次打卡时间
                    // 优化：直接匹配日期时间格式，不再依赖前缀文本（因为前缀可能包含不确定的空格或换行）
                    // 格式适配：yyyy/M/d H:m:s (允许单数位)
                    val dateRegex = "20\\d{2}/\\d{1,2}/\\d{1,2}\\s+\\d{1,2}:\\d{2}:\\d{2}".toRegex()
                    
                    // 先尝试在"打卡时间"附近查找，如果找不到则在全文查找
                    val timePrefixRegex = "打卡时间\\s*[：:]\\s*.*?(20\\d{2}/\\d{1,2}/\\d{1,2}\\s+\\d{1,2}:\\d{2}:\\d{2})".toRegex()
                    val prefixMatch = timePrefixRegex.find(fullText)
                    
                    if (prefixMatch != null) {
                        lastCheckInTime = prefixMatch.groupValues[1]
                    } else {
                        // 全文搜索日期格式
                        val dateMatch = dateRegex.find(fullText)
                        if (dateMatch != null) {
                            lastCheckInTime = dateMatch.value
                        } else {
                            // 记录解析失败的文本片段以便调试（仅记录相关部分）
                            val debugText = if (fullText.length > 200) fullText.takeLast(200) else fullText
                            logger.log("⚠️ 未能解析到时间，相关文本片段: $debugText", LogType.WARNING)
                        }
                    }
                    
                    logger.log("📊 打卡次数：$checkInCount 次")
                    logger.log("📅 最近一次打卡：$lastCheckInTime")
                    
                } catch (e: Exception) {
                    logger.log("⚠️ 获取统计信息失败: ${e.message}", LogType.WARNING)
                }

                // 如果解析失败，但确实是刚刚签到成功（非重复打卡），则使用当前时间兜底
                if (lastCheckInTime == "未知" && signResponseText.contains("签到成功")) {
                    lastCheckInTime = SimpleDateFormat("yyyy/MM/dd HH:mm:ss", Locale.getDefault()).format(Date())
                }

                return CheckInResult(true, checkInCount, lastCheckInTime)
            } else if (signResponseText.contains("登录凭证过期")) {
                logger.log("❌ 签到失败：登录凭证过期", LogType.ERROR)
                return CheckInResult(false)
            } else {
                logger.log("❌ 签到失败", LogType.ERROR)
                return CheckInResult(false)
            }

        } catch (e: Exception) {
            logger.log("❌ 发生异常: ${e.message}", LogType.ERROR)
            e.printStackTrace()
            return CheckInResult(false)
        }
    }

    private fun generateJitteredCoords(baseLat: Double, baseLng: Double, offsetRange: Double): Pair<Double, Double> {
        val sigma = offsetRange / 2.0
        val random = Random()
        
        var latOffset = random.nextGaussian() * sigma
        var lngOffset = random.nextGaussian() * sigma
        
        val latRad = baseLat * Math.PI / 180.0
        val lngScale = abs(cos(latRad))
        
        if (lngScale > 0.01) {
            lngOffset /= lngScale
        }
        
        var jitteredLat = baseLat + latOffset
        var jitteredLng = baseLng + lngOffset
        
        // Bounds check
        jitteredLat = jitteredLat.coerceIn(-85.0, 85.0)
        jitteredLng = jitteredLng.coerceIn(-180.0, 180.0)
        
        // Round to 6 decimals
        val lat = String.format("%.6f", jitteredLat).toDouble()
        val lng = String.format("%.6f", jitteredLng).toDouble()
        
        return Pair(lat, lng)
    }
}
