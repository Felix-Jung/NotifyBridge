package com.notifybridge.app.core.util

/**
 * 从通知标题与正文中智能提取一次性验证码（OTP）。
 * 仅在明确出现中英文验证码关键词附近匹配，并过滤金额、日期、尾号与纯单词误判。
 */
object OtpExtractor {

    private val OTP_KEYWORDS_REGEX = Regex(
        """(?i)(?:验证码|校验码|动态码|动态密码|动态口令|安全码|确认码|登录码|登陆码|短信码|一次性密码|otp|one[- ]?time\s+(?:code|passcode|password)|verification\s+code|security\s+code|passcode|verify\s+code|auth\s+code|login\s+code|\bcode\b|\bpin\b)""",
    )

    // 关键词后紧跟 4–8 位数字（如“验证码：482910”、“Your verification code is 928374.”）
    private val AFTER_KEYWORD_DIGITS = Regex(
        """(?i)(?:验证码|校验码|动态码|动态密码|动态口令|安全码|确认码|登录码|登陆码|短信码|一次性密码|otp|one[- ]?time\s+(?:code|passcode|password)|verification\s+code|security\s+code|passcode|verify\s+code|auth\s+code|login\s+code|\bcode\b|\bpin\b)(?:[（(【\[][^）)】\]\d]{0,20}[）)】\]])?(?:\s+(?:is|are))?[\s:：是为您,，。.\-（(【\[「“”"'<]*(?:[A-Z]-)?(\d{4,8})(?!\d|\.\d)""",
    )

    // 关键词前出现 4–8 位数字（如“654321（登录验证码，请勿泄露）”或“123456 is your code”）
    private val BEFORE_KEYWORD_DIGITS = Regex(
        """(?i)(?<!\d)(\d{4,8})[\s（(\[【]*(?:(?:[是为][您你]的|is\s+your)\s*(?:[A-Za-z][\w.&'-]*\s+){0,3})?\s*(?:登录|登陆|短信|动态|安全|一次性)?(?:验证码|校验码|动态码|动态密码|安全码|确认码|otp|verification\s+code|passcode|\bcode\b)""",
    )

    // 英文场景下允许含数字的 4–8 位字母数字验证码（如“code: A7B9K2.”）
    private val AFTER_ENGLISH_KEYWORD_ALNUM = Regex(
        """(?i)(?:otp|one[- ]?time\s+(?:code|passcode)|verification\s+code|security\s+code|passcode|verify\s+code|\bcode\b)(?:\s+is)?[\s:：\-]+([A-Z0-9]{4,8})(?![A-Za-z0-9]|\.\d)""",
    )

    private val CURRENCY_OR_UNIT_AFTER = Regex("""^\s*(?:元|块|rmb|usd|cny|%|小时|分钟|秒|天|年|月|日|号|折|件)""", RegexOption.IGNORE_CASE)
    private val TAIL_OR_AMOUNT_BEFORE = Regex("""(?:尾号|金额|支出|入账|余额|￥|¥|\$|订单号?|运单号?|单号|热线|电话|致电)\s*$""", RegexOption.IGNORE_CASE)

    fun extract(title: String, body: String): String? {
        val combined = buildString {
            if (body.isNotBlank()) append(body.trim())
            if (title.isNotBlank()) {
                if (isNotEmpty()) append('\n')
                append(title.trim())
            }
        }
        if (combined.isBlank() || !OTP_KEYWORDS_REGEX.containsMatchIn(combined)) {
            return null
        }

        // 1. 优先匹配关键词后的纯数字
        for (match in AFTER_KEYWORD_DIGITS.findAll(combined)) {
            val group = match.groups[1] ?: continue
            val candidate = group.value
            if (isLikelyValidCandidate(combined, group.range, candidate)) {
                return candidate
            }
        }

        // 2. 其次匹配关键词前的纯数字
        for (match in BEFORE_KEYWORD_DIGITS.findAll(combined)) {
            val group = match.groups[1] ?: continue
            val candidate = group.value
            if (isLikelyValidCandidate(combined, group.range, candidate)) {
                return candidate
            }
        }

        // 3. 最后尝试英文关键词后的字母数字组合（必须包含至少一位数字）
        for (match in AFTER_ENGLISH_KEYWORD_ALNUM.findAll(combined)) {
            val group = match.groups[1] ?: continue
            val candidate = group.value
            if (candidate.any { it.isDigit() } && isLikelyValidCandidate(combined, group.range, candidate)) {
                return candidate
            }
        }

        return null
    }

    private fun isLikelyValidCandidate(text: String, range: IntRange, candidate: String): Boolean {
        val afterStart = (range.last + 1).coerceAtMost(text.length)
        val afterEnd = (afterStart + 6).coerceAtMost(text.length)
        val afterSlice = text.substring(afterStart, afterEnd)
        if (CURRENCY_OR_UNIT_AFTER.containsMatchIn(afterSlice)) {
            return false
        }

        val beforeStart = (range.first - 6).coerceAtLeast(0)
        val beforeSlice = text.substring(beforeStart, range.first)
        if (TAIL_OR_AMOUNT_BEFORE.containsMatchIn(beforeSlice)) {
            return false
        }

        // 排除日期、电话等用横杠或斜杠连接的数字（2026-12-28、400-1234），但保留 G-482910 这类前缀
        val joinedBefore = range.first > 1 && text[range.first - 1] in "-/" && text[range.first - 2].isDigit()
        val joinedAfter = afterStart + 1 < text.length && text[afterStart] in "-/" && text[afterStart + 1].isDigit()
        if (joinedBefore || joinedAfter) {
            return false
        }
        // 避免把金额小数如 1234.56 当验证码
        if (afterStart < text.length && text[afterStart] == '.' && afterStart + 1 < text.length && text[afterStart + 1].isDigit()) {
            return false
        }
        // 拒绝明显全相同的占位数（如 0000）仅在正文不是测试语境时无需过度限制，这里保留真实性
        return candidate.length in 4..8
    }

    fun formatBarkTitle(baseTitle: String, appName: String, code: String): String {
        val cleanBase = baseTitle.trim().ifBlank { appName.trim() }
        if (cleanBase.contains(code)) return cleanBase
        return if (cleanBase.isBlank()) "验证码 $code" else "验证码 $code · $cleanBase"
    }

    fun formatBarkBody(body: String, code: String): String {
        val trimmed = body.trim()
        if (trimmed.contains(code) && OTP_KEYWORDS_REGEX.containsMatchIn(trimmed)) {
            return trimmed
        }
        return if (trimmed.isBlank()) "验证码 $code" else "验证码 $code\n$trimmed"
    }
}
