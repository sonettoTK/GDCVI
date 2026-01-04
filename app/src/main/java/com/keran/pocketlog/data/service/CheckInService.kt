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

class CheckInService {

    private val indexUrl = "https://jw.gdcvi.edu.cn/sx/DL/Index/3"
    private val loginUrl = "https://jw.gdcvi.edu.cn/sx/M/Sh"
    private val homeUrl = "https://jw.gdcvi.edu.cn/sx/ZhuJMB010306/ByJwb/"
    private val captchaUrl = "https://jw.gdcvi.edu.cn/sx/N/N1"
    private val fullSignUrl = "https://jw.gdcvi.edu.cn/sx/XsDkl/BcCz/"

    private val userAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

    interface Logger {
        fun log(message: String, type: LogType = LogType.INFO)
    }

    fun sign_in(account: Account, offsetRange: Double, logger: Logger): Boolean {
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
            // Manual extraction because OkHttp CookieJar handles storage but we might need the value explicitly
            // However, the Python script extracts it from Set-Cookie header manually.
            // Let's check the cookie store first, or check headers.
            
            // Python logic:
            // for part in captcha_response.headers.get('Set-Cookie').split(';'):
            //    if part.startswith('r='): ...
            
            // In OkHttp, we can check the cookie store or the response headers directly.
            // Let's check the store first as it's parsed.
            val cookies = cookieStore["jw.gdcvi.edu.cn"]?.values?.toList() ?: emptyList()
            for (cookie in cookies) {
                if (cookie.name == "r") {
                    captchaValue = cookie.value
                    break
                }
            }
            
            // Fallback to headers if not found in store (though it should be there)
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
                return false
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
            loginResponse.close() // Close body
            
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
                return false
            }

            // Extract Welcome Text
            // Simple extraction: find the text node containing "欢迎您"
            // Jsoup doesn't have stripped_strings iterator exactly like BS4, but we can search.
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
                
                // Fetch latest info (Optional implementation, skipping for MVP to save tokens/time, can add if needed)
                // The original script does a complex fetch here. 
                // For now, we assume success is enough.
                return true
            } else if (signResponseText.contains("登录凭证过期")) {
                logger.log("❌ 签到失败：登录凭证过期", LogType.ERROR)
                return false
            } else {
                logger.log("❌ 签到失败", LogType.ERROR)
                return false
            }

        } catch (e: Exception) {
            logger.log("❌ 发生异常: ${e.message}", LogType.ERROR)
            e.printStackTrace()
            return false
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
