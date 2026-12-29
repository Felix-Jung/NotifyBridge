package com.notifybridge.app.receiver

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast

class CopyOtpReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val code = intent?.getStringExtra(EXTRA_OTP_CODE)?.trim().orEmpty()
        if (code.isEmpty()) return

        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("验证码", code))
        Toast.makeText(context.applicationContext, "已复制验证码 $code", Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val EXTRA_OTP_CODE = "extra_otp_code"
    }
}
