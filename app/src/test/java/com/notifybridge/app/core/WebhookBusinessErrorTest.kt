package com.notifybridge.app.core

import com.notifybridge.app.core.push.webhookBusinessError
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class WebhookBusinessErrorTest {

    @Test
    fun botErrorsHiddenBehindHttp200_areDetected() {
        assertNotNull(webhookBusinessError("open.feishu.cn", """{"code":19001,"msg":"param invalid"}"""))
        assertNotNull(webhookBusinessError("oapi.dingtalk.com", """{"errcode":310000,"errmsg":"keywords not in content"}"""))
        assertNotNull(webhookBusinessError("qyapi.weixin.qq.com", """{"errcode":93000,"errmsg":"invalid webhook"}"""))
    }

    @Test
    fun successAndUnknownHosts_areNotFlagged() {
        assertNull(webhookBusinessError("open.feishu.cn", """{"code":0,"msg":"success"}"""))
        assertNull(webhookBusinessError("oapi.dingtalk.com", """{"errcode":0,"errmsg":"ok"}"""))
        assertNull(webhookBusinessError("example.com", """{"code":200}"""))
        assertNull(webhookBusinessError("open.feishu.cn", "not json"))
    }
}
