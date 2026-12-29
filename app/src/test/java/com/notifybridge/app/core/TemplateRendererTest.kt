package com.notifybridge.app.core

import com.notifybridge.app.core.model.NotificationEvent
import com.notifybridge.app.core.util.TemplateRenderer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplateRendererTest {

    @Test
    fun renderJsonTemplate_escapesSpecialAndControlChars_andKeepsBareNumeric() {
        val event = NotificationEvent(
            id = "evt-1",
            packageName = "com.tencent.mm",
            appName = "微信",
            title = "张三说：\"你好\\世界\"",
            body = "第一行\n第二行\r\t控制符\u0007结束",
            timestamp = 1735349107123L,
            deviceName = "备用机\"一号\"",
        )
        val template = """{"device":"{{device}}","app":"{{app}}","package":"{{package}}","title":"{{title}}","body":"{{body}}","timestamp":{{timestamp}},"timestampIso":"{{timestampIso}}","eventId":"{{eventId}}"}"""

        val rendered = TemplateRenderer.renderJsonTemplate(template, TemplateRenderer.buildVariables(event))
        val parsed = Json.parseToJsonElement(rendered).jsonObject

        assertEquals("备用机\"一号\"", parsed["device"]?.jsonPrimitive?.content)
        assertEquals("微信", parsed["app"]?.jsonPrimitive?.content)
        assertEquals("com.tencent.mm", parsed["package"]?.jsonPrimitive?.content)
        assertEquals(event.title, parsed["title"]?.jsonPrimitive?.content)
        assertEquals(event.body, parsed["body"]?.jsonPrimitive?.content)
        assertEquals(1735349107123L, parsed["timestamp"]?.jsonPrimitive?.long)
        assertTrue(parsed["timestampIso"]?.jsonPrimitive?.content?.endsWith("Z") == true)
        assertEquals("evt-1", parsed["eventId"]?.jsonPrimitive?.content)
    }

    @Test
    fun buildVariables_includesExtractedOtpCode() {
        val otpEvent = NotificationEvent(
            id = "evt-otp",
            packageName = "com.android.mms",
            appName = "短信",
            title = "阿里云",
            body = "您的验证码是 482910，请勿泄露",
        )
        assertEquals("482910", TemplateRenderer.buildVariables(otpEvent)["code"])

        val normalEvent = otpEvent.copy(id = "evt-normal", body = "晚上七点见")
        assertEquals("", TemplateRenderer.buildVariables(normalEvent)["code"])
    }

    @Test
    fun renderJsonTemplate_keepsUnknownPlaceholdersUntouched() {
        val template = """{"title":"{{title}}","extra":"{{unknown}}"}"""
        val rendered = TemplateRenderer.renderJsonTemplate(template, mapOf("title" to "Hi"))
        assertEquals("""{"title":"Hi","extra":"{{unknown}}"}""", rendered)
    }

    @Test
    fun renderJsonTemplate_handlesQuotedTimestampAndEscapedQuotesInTemplate() {
        val template = """{"ts":"{{timestamp}}","quote":"a \"{{title}}\" b"}"""
        val rendered = TemplateRenderer.renderJsonTemplate(
            template,
            mapOf("timestamp" to "12345", "title" to "x\"y\nz"),
        )
        val parsed = Json.parseToJsonElement(rendered).jsonObject
        assertEquals("12345", parsed["ts"]?.jsonPrimitive?.content)
        assertEquals("""a "x"y""" + "\nz\" b", parsed["quote"]?.jsonPrimitive?.content)
    }

    @Test
    fun parseHeadersJson_validAndBlankAndInvalidCases() {
        val valid = TemplateRenderer.parseHeadersJson("""{"Authorization":"Bearer abc","X-Custom":"123"}""")
        assertTrue(valid.isSuccess)
        assertEquals("Bearer abc", valid.getOrThrow()["Authorization"])
        assertEquals("123", valid.getOrThrow()["X-Custom"])

        val blank = TemplateRenderer.parseHeadersJson("   ")
        assertTrue(blank.isSuccess)
        assertTrue(blank.getOrThrow().isEmpty())

        assertTrue(TemplateRenderer.parseHeadersJson("""["not-an-object"]""").isFailure)
        assertTrue(TemplateRenderer.parseHeadersJson("""{"X-Obj":{"nested":true}}""").isFailure)
        assertTrue(TemplateRenderer.parseHeadersJson("""{invalid-json""").isFailure)
    }
}
