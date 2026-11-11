package com.example.model

enum class LengthUnit(val labelEn: String, val labelBn: String, val symbol: String, val toFeetFactor: Double) {
    FEET("Feet", "ফুট", "ft", 1.0),
    INCHES("Inches", "ইঞ্চি", "in", 1.0 / 12.0),
    METERS("Meters", "মিটার", "m", 3.280839895),
    CENTIMETERS("Centimeters", "সেন্টিমিটার", "cm", 0.03280839895),
    MILLIMETERS("Millimeters", "মিলিমিটার", "mm", 0.003280839895),
    YARDS("Yards (Gaj)", "গজ", "yd", 3.0),
    LINKS("Links (Kori)", "কড়ি / লিঙ্ক", "li", 0.66); // 1 Gunter link = 0.66 ft = 7.92 in

    fun toFeet(value: Double): Double = value * toFeetFactor
    fun fromFeet(feet: Double): Double = feet / toFeetFactor
}

enum class AreaUnit(
    val labelEn: String,
    val labelBn: String,
    val symbolEn: String,
    val symbolBn: String,
    val isWbTraditional: Boolean = false
) {
    SQUARE_FEET("Square Feet", "বর্গফুট", "sq ft", "বর্গফুট"),
    SQUARE_INCHES("Square Inches", "বর্গ ইঞ্চি", "sq in", "বর্গ ইঞ্চি"),
    SQUARE_METERS("Square Meters", "বর্গমিটার", "sq m", "বর্গমি."),
    SQUARE_YARDS("Square Yards", "বর্গগজ", "sq yd", "বর্গগজ"),
    DECIMAL("Decimal / Shotok", "শতক / ডেসিমেল", "Decimal", "শতক", true),
    KATHA("Katha", "কাঠা", "Katha", "কাঠা", true),
    BIGHA("Bigha", "বিঘা", "Bigha", "বিঘা", true),
    ACRE("Acre", "একর", "Acre", "একর", true),
    HECTARE("Hectare", "হেক্টর", "Hectare", "হেক্টর", false),
    CHATAK("Chatak", "ছটাক", "Chatak", "ছটাক", true);
}

data class ConversionSettings(
    val sqFtPerDecimal: Double = 435.6,
    val sqFtPerKatha: Double = 720.0,
    val kathaPerBigha: Double = 20.0,
    val sqFtPerAcre: Double = 43560.0
) {
    val sqFtPerBigha: Double get() = sqFtPerKatha * kathaPerBigha
    val sqFtPerChatak: Double get() = sqFtPerKatha / 16.0 // 1 Katha = 16 Chatak

    fun convertFromSqFt(sqFt: Double, unit: AreaUnit): Double {
        return when (unit) {
            AreaUnit.SQUARE_FEET -> sqFt
            AreaUnit.SQUARE_INCHES -> sqFt * 144.0
            AreaUnit.SQUARE_METERS -> sqFt / 10.7639104
            AreaUnit.SQUARE_YARDS -> sqFt / 9.0
            AreaUnit.DECIMAL -> sqFt / sqFtPerDecimal
            AreaUnit.KATHA -> sqFt / sqFtPerKatha
            AreaUnit.BIGHA -> sqFt / sqFtPerBigha
            AreaUnit.ACRE -> sqFt / sqFtPerAcre
            AreaUnit.HECTARE -> (sqFt / 10.7639104) / 10000.0
            AreaUnit.CHATAK -> sqFt / sqFtPerChatak
        }
    }

    fun convertToSqFt(value: Double, unit: AreaUnit): Double {
        return when (unit) {
            AreaUnit.SQUARE_FEET -> value
            AreaUnit.SQUARE_INCHES -> value / 144.0
            AreaUnit.SQUARE_METERS -> value * 10.7639104
            AreaUnit.SQUARE_YARDS -> value * 9.0
            AreaUnit.DECIMAL -> value * sqFtPerDecimal
            AreaUnit.KATHA -> value * sqFtPerKatha
            AreaUnit.BIGHA -> value * sqFtPerBigha
            AreaUnit.ACRE -> value * sqFtPerAcre
            AreaUnit.HECTARE -> (value * 10000.0) * 10.7639104
            AreaUnit.CHATAK -> value * sqFtPerChatak
        }
    }

    /**
     * West Bengal traditional land breakdown:
     * e.g. X Bigha, Y Katha, Z Chatak, and remaining sq ft.
     */
    fun toBighaKathaChatak(sqFt: Double): TraditionalWbBreakdown {
        if (sqFt <= 0.0) return TraditionalWbBreakdown(0, 0, 0, 0.0)
        val bigha = (sqFt / sqFtPerBigha).toInt()
        val remBigha = sqFt - (bigha * sqFtPerBigha)

        val katha = (remBigha / sqFtPerKatha).toInt()
        val remKatha = remBigha - (katha * sqFtPerKatha)

        val chatak = (remKatha / sqFtPerChatak).toInt()
        val remSqFt = remKatha - (chatak * sqFtPerChatak)

        return TraditionalWbBreakdown(bigha, katha, chatak, remSqFt)
    }
}

data class TraditionalWbBreakdown(
    val bigha: Int,
    val katha: Int,
    val chatak: Int,
    val remainderSqFt: Double
) {
    fun formatBn(): String {
        val parts = mutableListOf<String>()
        if (bigha > 0) parts.add("$bigha বিঘা")
        if (katha > 0) parts.add("$katha কাঠা")
        if (chatak > 0) parts.add("$chatak ছটাক")
        if (remainderSqFt > 0.01) parts.add(String.format("%.1f বর্গফুট", remainderSqFt))
        return if (parts.isEmpty()) "০ কাঠা" else parts.joinToString(" ")
    }

    fun formatEn(): String {
        val parts = mutableListOf<String>()
        if (bigha > 0) parts.add("$bigha Bigha")
        if (katha > 0) parts.add("$katha Katha")
        if (chatak > 0) parts.add("$chatak Chatak")
        if (remainderSqFt > 0.01) parts.add(String.format("%.1f sq ft", remainderSqFt))
        return if (parts.isEmpty()) "0 Katha" else parts.joinToString(" ")
    }
}
