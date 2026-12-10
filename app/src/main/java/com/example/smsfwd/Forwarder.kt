package com.example.smsfwd

import android.content.Context
import android.content.SharedPreferences
import android.telephony.SmsManager
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Properties
import javax.mail.Authenticator
import javax.mail.Message
import javax.mail.PasswordAuthentication
import javax.mail.Session
import javax.mail.Transport
import javax.mail.internet.InternetAddress
import javax.mail.internet.MimeMessage

object Forwarder {
    fun prefs(c: Context): SharedPreferences =
        c.getSharedPreferences("cfg", Context.MODE_PRIVATE)

    fun forward(c: Context, text: String) {
        val p = prefs(c)
        val log = StringBuilder()
        fun attempt(name: String, on: Boolean, block: () -> Unit) {
            if (!on) return
            try {
                block()
                log.append("$name: OK\n")
            } catch (e: Exception) {
                log.append("$name: ${e.message}\n")
            }
        }
        attempt("SMS", p.getBoolean("sms_on", false)) {
            sendSms(p.getString("sms_to", "") ?: "", text)
        }
        attempt("Email", p.getBoolean("mail_on", false)) { sendMail(p, text) }
        attempt("Telegram", p.getBoolean("tg_on", false)) { sendTelegram(p, text) }
        p.edit().putString("last", java.util.Date().toString() + "\n" + log).apply()
    }

    private fun sendSms(to: String, text: String) {
        require(to.isNotBlank()) { "no number" }
        val sm = SmsManager.getDefault()
        sm.sendMultipartTextMessage(to, null, sm.divideMessage(text), null, null)
    }

    private fun sendMail(p: SharedPreferences, text: String) {
        val user = (p.getString("mail_user", "") ?: "").trim()
        val pass = (p.getString("mail_pass", "") ?: "").replace(" ", "")
        val to = (p.getString("mail_to", "") ?: "").trim()
        val props = Properties()
        props["mail.smtp.host"] = "smtp.gmail.com"
        props["mail.smtp.port"] = "465"
        props["mail.smtp.ssl.enable"] = "true"
        props["mail.smtp.auth"] = "true"
        props["mail.smtp.connectiontimeout"] = "8000"
        props["mail.smtp.timeout"] = "8000"
        props["mail.smtp.writetimeout"] = "8000"
        val session = Session.getInstance(props, object : Authenticator() {
            override fun getPasswordAuthentication() = PasswordAuthentication(user, pass)
        })
        val msg = MimeMessage(session)
        msg.setFrom(InternetAddress(user))
        msg.setRecipients(Message.RecipientType.TO, InternetAddress.parse(to))
        msg.setSubject("SMS Forward", "UTF-8")
        msg.setText(text, "UTF-8")
        Transport.send(msg)
    }

    private fun sendTelegram(p: SharedPreferences, text: String) {
        val token = (p.getString("tg_token", "") ?: "").trim()
        val chat = (p.getString("tg_chat", "") ?: "").trim()
        val body = "chat_id=" + URLEncoder.encode(chat, "UTF-8") +
            "&text=" + URLEncoder.encode(text.take(4000), "UTF-8")
        val conn = URL("https://api.telegram.org/bot$token/sendMessage")
            .openConnection() as HttpURLConnection
        conn.requestMethod = "POST"
        conn.connectTimeout = 8000
        conn.readTimeout = 8000
        conn.doOutput = true
        conn.outputStream.use { it.write(body.toByteArray()) }
        val code = conn.responseCode
        if (code != 200) {
            val err = conn.errorStream?.bufferedReader()?.readText() ?: ""
            throw Exception("HTTP $code $err")
        }
    }
}
