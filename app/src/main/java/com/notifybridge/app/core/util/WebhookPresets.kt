package com.notifybridge.app.core.util

data class WebhookPreset(
    val id: String,
    val label: String,
    val defaultChannelName: String,
    val urlPlaceholder: String,
    val method: String = "POST",
    val headersJson: String = """{"Content-Type":"application/json; charset=utf-8"}""",
    val bodyTemplate: String,
    val tip: String,
)

object WebhookPresets {

    val all: List<WebhookPreset> = listOf(
        WebhookPreset(
            id = "feishu",
            label = "飞书机器人",
            defaultChannelName = "飞书通知机器人",
            urlPlaceholder = "https://open.feishu.cn/open-apis/bot/v2/hook/你的Token",
            bodyTemplate = """{"msg_type":"text","content":{"text":"[{{device}}] {{app}} · {{title}}\n{{body}}"}}""",
            tip = "飞书群 → 群设置 → 群机器人 → 添加自定义机器人并复制 Webhook；走手机厂商系统推送，国内直连最稳不掉线。",
        ),
        WebhookPreset(
            id = "dingtalk",
            label = "钉钉机器人",
            defaultChannelName = "钉钉通知机器人",
            urlPlaceholder = "https://oapi.dingtalk.com/robot/send?access_token=你的Token",
            bodyTemplate = """{"msgtype":"text","text":{"content":"[{{device}}] {{app}} · {{title}}\n{{body}}"}}""",
            tip = "钉钉群 → 群设置 → 机器人 → 自定义机器人；若开启安全关键词，可在模板开头加上对应关键词。",
        ),
        WebhookPreset(
            id = "wecom",
            label = "企业微信",
            defaultChannelName = "企业微信机器人",
            urlPlaceholder = "https://qyapi.weixin.qq.com/cgi-bin/webhook/send?key=你的Key",
            bodyTemplate = """{"msgtype":"text","text":{"content":"[{{device}}] {{app}} · {{title}}\n{{body}}"}}""",
            tip = "企业微信群 → 群机器人 → 添加机器人并复制 Webhook；可直接在微信或企业微信实时收消息。",
        ),
        WebhookPreset(
            id = "ntfy",
            label = "ntfy 推送",
            defaultChannelName = "ntfy 通知推送",
            urlPlaceholder = "https://ntfy.sh",
            bodyTemplate = """{"topic":"请替换成你的随机主题名","title":"[{{device}}] {{app}} · {{title}}","message":"{{body}}"}""",
            tip = "填写 ntfy 服务器地址（如 https://ntfy.sh），把模板里的 topic 改成高随机字符串，在 ntfy App 订阅同一主题即可。",
        ),
        WebhookPreset(
            id = "generic",
            label = "通用 JSON",
            defaultChannelName = "Webhook 通道",
            urlPlaceholder = "https://example.com/webhook",
            bodyTemplate = """{"device":"{{device}}","app":"{{app}}","package":"{{package}}","title":"{{title}}","body":"{{body}}","timestamp":{{timestamp}},"timestampIso":"{{timestampIso}}","eventId":"{{eventId}}"}""",
            tip = "标准结构化 JSON，适合对接自建服务、Home Assistant、n8n 或其他 Webhook 接口。",
        ),
    )
}
