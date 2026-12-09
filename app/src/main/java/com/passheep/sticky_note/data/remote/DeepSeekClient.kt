package com.passheep.sticky_note.data.remote

import java.io.IOException
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * DeepSeek 语音链路：ASR 转写 + chat 整理。
 *
 * 不复用接入平台那个 OkHttpClient —— 那个带 ApiKeyInterceptor 和
 * DynamicBaseUrlInterceptor，会把请求塞上平台密钥、还把域名改到平台地址，
 * 打到 api.deepseek.com 上必然失败。这里单开一个干净的客户端。
 */
@Singleton
class DeepSeekClient @Inject constructor() {

    data class PolishResult(
        val title: String,
        /** 整理失败、直接用了识别原文时为 true */
        val fellBackToRaw: Boolean,
    )

    data class KeyStatus(
        val ok: Boolean,
        val message: String,
    )

    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    /**
     * 验密钥：打余额接口。不烧 token、不耗时，能一次分清
     * 「密钥错」「没钱了」「网不通」，省得用户录一段话再猜是哪出了问题。
     */
    suspend fun checkKey(apiKey: String): KeyStatus = withContext(Dispatchers.IO) {
        val key = normalizeKey(apiKey)
        if (key.isEmpty()) return@withContext KeyStatus(false, "先把密钥填上")
        val note = if (key.length != apiKey.trim().length) "（已自动去掉空格和全角字符）" else ""
        try {
            val request = Request.Builder()
                .url(BALANCE_URL)
                .header("Authorization", "Bearer $key")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                val payload = response.body?.string().orEmpty()
                when {
                    response.isSuccessful -> KeyStatus(true, "密钥可用${balanceSuffix(payload)}$note")
                    response.code == 401 -> KeyStatus(false, "密钥不对，看看是不是少复制或多粘了字符$note")
                    response.code == 402 -> KeyStatus(false, "密钥没问题，但账户余额不足")
                    response.code == 403 -> KeyStatus(false, "这个密钥没有调用权限")
                    response.code == 429 -> KeyStatus(false, "请求太频繁，等几秒再试")
                    else -> KeyStatus(false, "连接失败（${response.code}）${payload.take(60)}")
                }
            }
        } catch (e: IOException) {
            KeyStatus(false, "网不通：${e.message ?: "检查手机网络"}")
        } catch (e: IllegalArgumentException) {
            // 手机输入法会把半角符号换成全角，Header 里塞不进非法字符就会走到这儿
            KeyStatus(false, "密钥里有特殊字符，重新复制一遍纯英文的那串")
        }
    }

    /**
     * 只留可见 ASCII。手机输入法/微信复制常夹带全角连字符、零宽空格、BOM、换行，
     * 这些东西进 Authorization 头会被 OkHttp 直接拒掉，报一句谁也看不懂的英文。
     */
    private fun normalizeKey(raw: String): String = raw.filter { it.code in 0x21..0x7E }

    /** 余额接口能读到就顺手报一下余钱，读不到不影响「密钥可用」这个结论 */
    private fun balanceSuffix(payload: String): String = runCatching {
        val info = json.parseToJsonElement(payload)
            .jsonObject["balance_infos"]
            ?.jsonArray
            ?.firstOrNull()
            ?.jsonObject
        val total = info?.get("total_balance")?.jsonPrimitive?.contentOrNull
        val currency = info?.get("currency")?.jsonPrimitive?.contentOrNull
        if (total.isNullOrBlank()) "" else "，余额 ${currency.orEmpty()} $total".replace("CNY ", "¥")
    }.getOrDefault("")

    suspend fun transcribe(apiKey: String, wav: ByteArray): String = withContext(Dispatchers.IO) {
        val key = normalizeKey(apiKey)
        require(key.isNotEmpty()) { "请先在设置里填写 DeepSeek 密钥" }
        val body = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "file",
                "voice.wav",
                wav.toRequestBody("audio/wav".toMediaType()),
            )
            .build()
        val request = Request.Builder()
            .url(ASR_URL)
            .header("Authorization", "Bearer $key")
            .post(body)
            .build()
        client.newCall(request).execute().use { response ->
            val payload = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException(friendlyAsrError(response.code, payload))
            }
            val text = runCatching {
                json.parseToJsonElement(payload).jsonObject["text"]?.jsonPrimitive?.contentOrNull
            }.getOrNull()?.trim()
            if (text.isNullOrBlank()) throw IOException("没听清，再说一次试试")
            text
        }
    }

    /**
     * 把口述原文压成一条待办标题：去套话、去口水话、以改口后的说法为准。
     * 失败不抛，降级用原文，录一次不能因为整理挂了就白说。
     */
    suspend fun polish(apiKey: String, raw: String): PolishResult = withContext(Dispatchers.IO) {
        val text = raw.trim()
        val key = normalizeKey(apiKey)
        if (key.isEmpty() || text.isBlank()) {
            return@withContext PolishResult(text, true)
        }
        val cleaned = runCatching { requestPolish(key, text) }.getOrNull()
            ?.let(::sanitizeTitle)
            ?.takeIf { it.isNotBlank() }
        if (cleaned == null) {
            PolishResult(sanitizeTitle(text), true)
        } else {
            PolishResult(cleaned, false)
        }
    }

    private fun requestPolish(apiKey: String, raw: String): String {
        val body = buildJsonObject {
            // >>> GEN deepseek-contract chat-params   由 _sync_deepseek.py 生成，别手改
            put("model", "deepseek-chat")
            put("temperature", 0.2)
            put("max_tokens", 80)
            // <<< GEN deepseek-contract chat-params
            put("stream", false)
            put(
                "messages",
                buildJsonArray {
                    add(
                        buildJsonObject {
                            put("role", "system")
                            put("content", SYSTEM_PROMPT)
                        },
                    )
                    add(
                        buildJsonObject {
                            put("role", "user")
                            put("content", raw)
                        },
                    )
                },
            )
        }.toString()

        val request = Request.Builder()
            .url(CHAT_URL)
            .header("Authorization", "Bearer $apiKey")
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()
        client.newCall(request).execute().use { response ->
            val payload = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException("整理失败 ${response.code}")
            }
            val content = json.parseToJsonElement(payload)
                .jsonObject["choices"]
                ?.let { it as? kotlinx.serialization.json.JsonArray }
                ?.firstOrNull()
                ?.jsonObject?.get("message")
                ?.jsonObject?.get("content")
                ?.jsonPrimitive?.contentOrNull
                ?: throw IOException("整理结果为空")
            return content
        }
    }

    /** 模型偶尔会自作主张加引号、"待办："前缀或句号，这里统一剥掉 */
    private fun sanitizeTitle(source: String): String {
        var text = source.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty()
        text = text.trim('"', '\'', '“', '”', '‘', '’', '「', '」', ' ', '\t', '。', '.', '，', ',', '：', ':')
        listOf("待办标题：", "待办：", "标题：", "输出：", "答案是", "结果：").forEach { prefix ->
            if (text.startsWith(prefix)) text = text.removePrefix(prefix).trim()
        }
        return text.trim('"', '\'', '“', '”', '「', '」', '。', '.', ' ')
    }

    private fun friendlyAsrError(code: Int, payload: String): String = when (code) {
        400 -> "音频格式不对，请重录"
        401 -> "DeepSeek 密钥无效，去设置里检查一下"
        402 -> "DeepSeek 余额不足"
        408, 504 -> "识别超时，网络太慢或录音太长"
        413 -> "录音太大了，说短一点"
        429 -> "请求太频繁，等几秒再试"
        503 -> "DeepSeek 服务繁忙，稍后再试"
        else -> "识别失败（$code）${payload.take(80)}"
    }

    private companion object {
        // >>> GEN deepseek-contract urls   由 _sync_deepseek.py 生成，别手改
        const val ASR_URL = "https://api.deepseek.com/v1/tools/asr"
        const val CHAT_URL = "https://api.deepseek.com/chat/completions"
        const val BALANCE_URL = "https://api.deepseek.com/user/balance"
        // <<< GEN deepseek-contract urls

        // >>> GEN deepseek-contract system-prompt   由 _sync_deepseek.py 生成，别手改
        val SYSTEM_PROMPT = """
            你把用户口述的一句话改写成一条待办标题。只输出标题本身。

            规则：
            1. 只输出一行纯文本。不要引号、不要句号、不要前缀、不要解释、不要换行。
            2. 删掉"说这句话"的动作：帮我记一下、记一下、添加、新增、待办、提醒我、记到便利贴上、麻烦你、你帮我。
            3. 删掉口水话和语气词：嗯、呃、那个、就是说、然后、反正、哈、哦、啊、嘛，以及无意义的重复词。
            4. 说了半截又改口的，以改口后的为准。
            5. 保留关键信息：人名、地名、物品、数字、时间。不要补充原文没有的内容。
            6. 不要改专业词、专有名词的写法。
            7. 一句话里塞了好几件事，只留最主要的一件，不要硬拼。
            8. 尽量 20 字以内，越短越好。

            示例：
            输入：帮我记一下明天下午三点去中心医院体检
            输出：明天下午三点 中心医院体检

            输入：呃那个添加测试叽哩呱啦的环节
            输出：测试叽里呱啦环节

            输入：嗯我想想啊就是那个把钢笔拿回来交到办公室去
            输出：把钢笔拿回来交到办公室
        """.trimIndent()
        // <<< GEN deepseek-contract system-prompt
    }
}
