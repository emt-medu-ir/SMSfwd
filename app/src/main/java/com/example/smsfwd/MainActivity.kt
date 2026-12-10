package com.example.smsfwd

import android.Manifest
import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.widget.*

class MainActivity : Activity() {
    private val fields = LinkedHashMap<String, EditText>()
    private val checks = LinkedHashMap<String, CheckBox>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestPermissions(
            arrayOf(
                Manifest.permission.RECEIVE_SMS,
                Manifest.permission.SEND_SMS,
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.READ_CALL_LOG
            ), 1
        )

        val p = Forwarder.prefs(this)
        val pad = (16 * resources.displayMetrics.density).toInt()
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(pad, pad * 2, pad, pad)

        fun label(t: String) {
            val v = TextView(this)
            v.text = t
            v.textSize = 18f
            v.setPadding(0, pad, 0, 0)
            root.addView(v)
        }
        fun check(key: String, t: String) {
            val c = CheckBox(this)
            c.text = t
            c.isChecked = p.getBoolean(key, false)
            checks[key] = c
            root.addView(c)
        }
        fun field(key: String, hint: String, secret: Boolean = false) {
            val e = EditText(this)
            e.hint = hint
            e.setText(p.getString(key, ""))
            e.inputType = if (secret)
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            else InputType.TYPE_CLASS_TEXT
            fields[key] = e
            root.addView(e)
        }

        label("ارسال پیامک")
        check("sms_on", "فعال")
        field("sms_to", "شماره مقصد با +کد کشور")

        label("ایمیل (Gmail)")
        check("mail_on", "فعال")
        field("mail_user", "آدرس Gmail فرستنده")
        field("mail_pass", "App Password", true)
        field("mail_to", "ایمیل مقصد")

        label("تلگرام")
        check("tg_on", "فعال")
        field("tg_token", "Token", true)
        field("tg_chat", "ChatId")

        fun saveAll() {
            val ed = p.edit()
            fields.forEach { (k, v) -> ed.putString(k, v.text.toString().trim()) }
            checks.forEach { (k, v) -> ed.putBoolean(k, v.isChecked) }
            ed.apply()
        }

        val status = TextView(this)
        status.text = p.getString("last", "")

        val saveBtn = Button(this)
        saveBtn.text = "ذخیره"
        saveBtn.setOnClickListener {
            saveAll()
            Toast.makeText(this, "ذخیره شد", Toast.LENGTH_SHORT).show()
        }

        val testBtn = Button(this)
        testBtn.text = "ارسال تست"
        testBtn.setOnClickListener {
            saveAll()
            status.text = "در حال ارسال..."
            Thread {
                Forwarder.forward(applicationContext, "✅ test message")
                runOnUiThread { status.text = p.getString("last", "") }
            }.start()
        }

        root.addView(saveBtn)
        root.addView(testBtn)
        root.addView(status)

        val sv = ScrollView(this)
        sv.addView(root)
        setContentView(sv)
    }
}
