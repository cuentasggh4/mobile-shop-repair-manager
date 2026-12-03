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

    // --- Job number (folio) ---
    /** Consecutive folio: no date and no monthly restart, so a shop can continue its own numbering. */
    fun continuousFolio(context: Context): Boolean = prefs(context).getBoolean("folio_continuous", false)
    fun setContinuousFolio(context: Context, value: Boolean) {
        prefs(context).edit().putBoolean("folio_continuous", value).apply()
    }

    fun nextFolio(context: Context): Int = prefs(context).getInt("folio_next", 1).coerceAtLeast(1)
    fun setNextFolio(context: Context, value: Int) {
        prefs(context).edit().putInt("folio_next", value.coerceAtLeast(1)).apply()
    }

    /** "PREFIX-123", or just "123" when the prefix is empty. */
    fun formatContinuousFolio(prefix: String, seq: Int): String {
        val clean = prefix.trim().replace(Regex("\\s+"), "-").trim('-')
        return if (clean.isEmpty()) seq.toString() else "$clean-$seq"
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
