package com.shvnnty.tapsocial

import android.content.Context
import android.nfc.NfcAdapter
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences(NfcLinkService.PREFS, Context.MODE_PRIVATE)
        val pad = (20 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        val status = TextView(this).apply { textSize = 16f; setPadding(0, 0, 0, pad) }

        val ig = EditText(this).apply {
            hint = "Instagram username"
            setSingleLine()
            setText(prefs.getString("ig", "shvnnty"))
        }
        val fb = EditText(this).apply {
            hint = "Facebook username"
            setSingleLine()
            setText(prefs.getString("fb", ""))
        }

        val group = RadioGroup(this)
        val rIg = RadioButton(this).apply { text = "Instagram only"; id = 1 }
        val rFb = RadioButton(this).apply { text = "Facebook only"; id = 2 }
        val rAlt = RadioButton(this).apply { text = "Alternate each tap (IG, FB, IG...)"; id = 3 }
        group.addView(rIg); group.addView(rFb); group.addView(rAlt)
        when (prefs.getInt("mode", 0)) {
            0 -> rIg.isChecked = true
            1 -> rFb.isChecked = true
            else -> rAlt.isChecked = true
        }

        val save = Button(this).apply {
            text = "Save"
            setOnClickListener {
                prefs.edit()
                    .putString("ig", ig.text.toString().trim().removePrefix("@"))
                    .putString("fb", fb.text.toString().trim().removePrefix("@"))
                    .putInt("mode", when (group.checkedRadioButtonId) { 1 -> 0; 2 -> 1; else -> 2 })
                    .putInt("next", 0)
                    .apply()
                Toast.makeText(this@MainActivity, "Saved. Tap another NFC phone!", Toast.LENGTH_SHORT).show()
            }
        }

        root.addView(status)
        root.addView(ig)
        root.addView(fb)
        root.addView(group)
        root.addView(save)
        setContentView(ScrollView(this).apply { addView(root) })

        val nfc = NfcAdapter.getDefaultAdapter(this)
        status.text = when {
            nfc == null -> "This phone has no NFC."
            !nfc.isEnabled -> "NFC is off. Turn it on in Settings."
            else -> "NFC ready. Keep this screen on and tap the other phone to the back of this one."
        }
    }
}
