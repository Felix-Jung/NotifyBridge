package com.notifybridge.app.core

import com.notifybridge.app.core.util.OtpExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OtpExtractorTest {

    @Test
    fun extract_chineseOtpFormats() {
        assertEquals(
            "482910",
            OtpExtractor.extract("短信", "【阿里云】验证码 482910，5分钟内有效，请勿泄露给他人。"),
        )
        assertEquals(
            "009123",
            OtpExtractor.extract("招商银行", "您的动态密码为：009123，请勿告知他人。"),
        )
        assertEquals(
            "654321",
            OtpExtractor.extract("短信", "654321（登录验证码，5分钟内有效）"),
        )
        assertEquals(
            "1234",
            OtpExtractor.extract("校验码", "本次操作校验码是 1234"),
        )
    }

    @Test
    fun extract_englishOtpFormats() {
        assertEquals(
            "928374",
            OtpExtractor.extract("Google", "Your verification code is 928374."),
        )
        assertEquals(
            "492018",
            OtpExtractor.extract("GitHub", "OTP: 492018 for sign in"),
        )
        assertEquals(
            "A7B9K2",
            OtpExtractor.extract("Service", "Use code: A7B9K2 to verify your account."),
        )
    }

    @Test
    fun extract_commonRealWorldWrappers() {
        val cases = listOf(
            "您的短信验证码为【123456】，请勿泄露" to "123456",
            "验证码[123456]，5分钟内有效" to "123456",
            "验证码：“123456”，请勿转发" to "123456",
            "您的验证码（切勿告知他人）：123456" to "123456",
            "G-482910 is your Google verification code." to "482910",
            "G-482910 是您的 Google 验证码。" to "482910",
            "123456 is your Amazon OTP. Do not share it." to "123456",
        )
        val wrong = cases.filter { (text, code) -> OtpExtractor.extract("短信", text) != code }
            .map { (text, _) -> "$text => ${OtpExtractor.extract("短信", text)}" }
        assertEquals(emptyList<String>(), wrong)
    }

    @Test
    fun extract_rejectsFalsePositives() {
        assertNull(OtpExtractor.extract("招商银行", "尾号 8834 的储蓄卡支出 68.00 元（美团外卖）。"))
        assertNull(OtpExtractor.extract("顺丰速运", "您的订单 2026122801 已发货"))
        assertNull(OtpExtractor.extract("客服", "验证码服务已到期，续费仅需 2026 元"))
        assertNull(OtpExtractor.extract("微信", "晚上七点老地方见，别忘带门禁卡"))
        assertNull(OtpExtractor.extract("Alert", "Please use code immediately to sign in"))
    }
}
