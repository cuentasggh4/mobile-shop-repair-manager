package com.example.util

import android.content.Context
import com.example.data.model.RepairStage
import java.security.MessageDigest

/** Small local settings added after v1.9: commissions, repurchase alerts, WhatsApp templates, discount PIN. */
object V2Prefs {
    private const val PREFS = "v2_prefs"
    private const val KEY_COMMISSION = "commission_percent"
    private const val KEY_REPURCHASE_MONTHS = "repurchase_months"
    private const val KEY_WA_AUTO = "wa_auto_prompt"
    private const val KEY_PIN_HASH = "discount_pin_hash"

    const val DEFAULT_COMMISSION = 10f
    const val DEFAULT_REPURCHASE_MONTHS = 18

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun commissionPercent(context: Context): Float = prefs(context).getFloat(KEY_COMMISSION, DEFAULT_COMMISSION)
    fun setCommissionPercent(context: Context, value: Float) {
        prefs(context).edit().putFloat(KEY_COMMISSION, value.coerceIn(0f, 100f)).apply()
    }

    fun repurchaseMonths(context: Context): Int = prefs(context).getInt(KEY_REPURCHASE_MONTHS, DEFAULT_REPURCHASE_MONTHS)
    fun setRepurchaseMonths(context: Context, months: Int) {
        prefs(context).edit().putInt(KEY_REPURCHASE_MONTHS, months.coerceIn(1, 120)).apply()
    }

    /** When true, every status change opens the WhatsApp message preview for the customer. */
    fun waAutoPrompt(context: Context): Boolean = prefs(context).getBoolean(KEY_WA_AUTO, true)
    fun setWaAutoPrompt(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean(KEY_WA_AUTO, value).apply()
    }

    /** Custom WhatsApp text for a stage; blank means "use the built-in template". */
    fun waTemplate(context: Context, stage: RepairStage): String =
        prefs(context).getString("wa_tpl_${stage.name}", "") ?: ""

    fun setWaTemplate(context: Context, stage: RepairStage, text: String) {
        prefs(context).edit().putString("wa_tpl_${stage.name}", text).apply()
    }

    // --- Discount PIN ---
    fun hasPin(context: Context): Boolean = !prefs(context).getString(KEY_PIN_HASH, "").isNullOrEmpty()

    fun setPin(context: Context, pin: String) {
        prefs(context).edit().putString(KEY_PIN_HASH, if (pin.isBlank()) "" else hash(pin)).apply()
    }

    fun checkPin(context: Context, pin: String): Boolean {
        val saved = prefs(context).getString(KEY_PIN_HASH, "") ?: ""
        return saved.isEmpty() || saved == hash(pin)
    }

    private fun hash(pin: String): String =
        MessageDigest.getInstance("SHA-256").digest(("repair-shop:" + pin).toByteArray())
            .joinToString("") { "%02x".format(it) }
}
