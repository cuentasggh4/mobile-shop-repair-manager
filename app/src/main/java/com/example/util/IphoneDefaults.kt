package com.example.util

import com.example.data.entity.IphonePriceEntity

/** Starting iPhone screen price table (from the shop's spreadsheet). null = that quality is not offered. */
object IphoneDefaults {
    private fun row(model: String, incell: Double?, oled: Double?, original: Double?, discountable: Boolean, order: Int) =
        IphonePriceEntity(
            model = model,
            incell = incell,
            oled = oled,
            original = original,
            discountable = discountable,
            sortOrder = order
        )

    val rows: List<IphonePriceEntity> = listOf(
        row("IPHONE 5G, 5C, 5S", 650.0, null, null, true, 0),
        row("IPHONE 6S, 6G", 800.0, null, null, true, 1),
        row("IPHONE 6SPLUS, 6PLUS", 900.0, null, null, true, 2),
        row("IPHONE 7G Y 8G", 900.0, null, null, true, 3),
        row("IPHONE 8 PLUS Y 7PLUS", 900.0, null, null, true, 4),
        row("IPHONE X", 1500.0, 1800.0, null, true, 5),
        row("IPHONE XSMAX", 1600.0, 1900.0, null, true, 6),
        row("IPHONE XS", 1500.0, 1800.0, null, true, 7),
        row("IPHONE XR", 1500.0, 1800.0, null, true, 8),
        row("IPHONE 11", 1500.0, 1900.0, null, true, 9),
        row("IPHONE 11 PRO", 1500.0, 1900.0, null, true, 10),
        row("IPHONE 11 PRO MAX", 1800.0, 2200.0, null, true, 11),
        row("IPHONE 12 MINI", 1800.0, 2600.0, null, true, 12),
        row("IPHONE 12 / 12 PRO", 1800.0, 2600.0, 3200.0, true, 13),
        row("IPHONE 12 PRO MAX", 2300.0, 3300.0, 3900.0, true, 14),
        row("IPHONE 13", 1800.0, 2300.0, 2800.0, true, 15),
        row("IPHONE 13 PRO", 1800.0, 2600.0, 6000.0, true, 16),
        row("IPHONE 13 PRO MAX", 2000.0, 2800.0, 3500.0, true, 17),
        row("IPHONE 13 MINI", 1900.0, 2800.0, null, true, 18),
        row("IPHONE 14", 1800.0, 2500.0, 2900.0, true, 19),
        row("IPHONE 14 PLUS", 2000.0, 2700.0, null, true, 20),
        row("IPHONE 14 PRO", 1550.0, 2350.0, 4500.0, false, 21),
        row("IPHONE 14 PRO MAX", 1850.0, 2350.0, 4500.0, false, 22),
        row("IPHONE 15", 1900.0, 3000.0, 4500.0, false, 23),
        row("IPHONE 15 PRO", 1550.0, 2550.0, 3500.0, false, 24),
        row("IPHONE 15 PLUS", 1550.0, 2850.0, 4500.0, false, 25),
        row("IPHONE 15 PRO MAX", 1850.0, 2850.0, 4500.0, false, 26),
        row("IPHONE 16", 1900.0, 2500.0, 4600.0, false, 27),
        row("IPHONE 16 PRO", 2100.0, 2850.0, 4300.0, false, 28),
        row("IPHONE 16 PLUS", 2800.0, null, 4400.0, false, 29),
        row("IPHONE 16 PRO MAX", 2300.0, 3000.0, 5500.0, false, 30),
        row("IPHONE 17 PRO", 2100.0, null, 5500.0, false, 31),
        row("IPHONE 17 PRO MAX", 2100.0, null, 6500.0, false, 32),
        row("IPHONE 17", null, null, 5000.0, false, 33)
    )
}
