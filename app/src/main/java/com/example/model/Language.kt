package com.example.model

enum class AppLanguage {
    ENGLISH,
    BENGALI;

    fun toggle(): AppLanguage = if (this == ENGLISH) BENGALI else ENGLISH
}

object LanguageManager {
    fun toBengaliDigits(input: String): String {
        val bnDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
        val sb = StringBuilder()
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(bnDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun parseLocalDouble(input: String): Double? {
        if (input.isBlank()) return null
        val bnDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
        val sb = StringBuilder()
        for (ch in input.trim()) {
            val bnIndex = bnDigits.indexOf(ch)
            if (bnIndex != -1) {
                sb.append('0' + bnIndex)
            } else if (ch == ',') {
                // ignore thousands separator
            } else {
                sb.append(ch)
            }
        }
        return sb.toString().toDoubleOrNull()
    }

    fun formatNumber(value: Double, decimals: Int = 2, lang: AppLanguage = AppLanguage.ENGLISH): String {
        val formatted = if (decimals == 0) {
            String.format("%,.0f", value)
        } else {
            String.format("%,.${decimals}f", value)
        }
        return if (lang == AppLanguage.BENGALI) toBengaliDigits(formatted) else formatted
    }
}

class AppStrings(private val lang: AppLanguage) {
    val isBn: Boolean get() = lang == AppLanguage.BENGALI

    val appTitle: String get() = if (isBn) "জমি পরিমাপ ক্যালকুলেটর" else "JomiPorimap Land Calculator"
    val subtitle: String get() = if (isBn) "পশ্চিমবঙ্গ সার্বজনীন জমি জরিপ ও ক্ষেত্রফল পরিমাপক" else "Universal Land Area Calculator for West Bengal"

    // Steps
    val step1Title: String get() = if (isBn) "১. বাহুর সংখ্যা" else "1. Number of Sides"
    val step2Title: String get() = if (isBn) "২. বাহুর মাপ" else "2. Side Lengths"
    val step3Title: String get() = if (isBn) "৩. জ্যামিতিক পদ্ধতি" else "3. Geometry Method"
    val step4Title: String get() = if (isBn) "৪. অতিরিক্ত জ্যামিতি" else "4. Additional Geometry"
    val step5Title: String get() = if (isBn) "৫. ফলাফল ও হিসাব" else "5. Results & Survey"

    val sidesQuestion: String get() = if (isBn) "আপনার জমির কয়টি বাহু / সীমানা রয়েছে?" else "How many sides does your land have?"
    val sidesPromptRange: String get() = if (isBn) "৩ থেকে ১০০ টি বাহু নির্ধারণ করুন" else "Enter integer between 3 and 100"
    val shapePresets: String get() = if (isBn) "জনপ্রিয় জমির আকৃতি:" else "Quick Shape Presets:"

    val triangle: String get() = if (isBn) "ত্রিভুজ (৩)" else "Triangle (3)"
    val quadrilateral: String get() = if (isBn) "চতুর্ভুজ (৪)" else "Quad / 4-sided"
    val pentagon: String get() = if (isBn) "পঞ্চভুজ (৫)" else "Pentagon (5)"
    val hexagon: String get() = if (isBn) "ষড়ভুজ (৬)" else "Hexagon (6)"
    val heptagon: String get() = if (isBn) "সপ্তভুজ (৭)" else "Heptagon (7)"
    val octagon: String get() = if (isBn) "অষ্টভুজ (৮)" else "Octagon (8)"

    val sideLabel: (Int) -> String = { index ->
        if (isBn) "বাহু ${LanguageManager.toBengaliDigits((index + 1).toString())}" else "Side ${index + 1}"
    }

    val vertexLabel: (Int) -> String = { index ->
        if (isBn) "শীর্ষবিন্দু ${LanguageManager.toBengaliDigits((index + 1).toString())}" else "Vertex ${index + 1}"
    }

    val diagonalLabel: (Int) -> String = { index ->
        if (isBn) "কর্ণ ${LanguageManager.toBengaliDigits((index + 1).toString())}" else "Diagonal ${index + 1}"
    }

    val angleLabel: (Int) -> String = { index ->
        if (isBn) "অভ্যন্তরীণ কোণ ${LanguageManager.toBengaliDigits((index + 1).toString())}" else "Interior Angle ${index + 1}"
    }

    val methodTitle: String get() = if (isBn) "পরিমাপ পদ্ধতি নির্বাচন করুন:" else "Select Calculation Method:"
    val methodTriangulation: String get() = if (isBn) "পদ্ধতি গ: বাহুর মাপ + কর্ণ (ত্রিভুজায়ন)" else "Method C: Side Lengths + Diagonals"
    val methodTriangulationDesc: String get() = if (isBn) "জমির অভ্যন্তরীণ কর্ণ মেপে হেরনের সূত্রে নিখুঁত হিসাব (অমিনদের সর্বাধিক ব্যবহৃত)" else "Triangulate polygon using diagonals & Heron's formula (Surveyor Standard)"
    val methodCoordinates: String get() = if (isBn) "পদ্ধতি ক: স্থানাঙ্ক (Coordinates / GPS)" else "Method A: Coordinates (X, Y / GPS)"
    val methodCoordinatesDesc: String get() = if (isBn) "প্রতিটি কোণার X, Y বা জিপিএস পয়েন্ট দিয়ে সুলেস সূত্রে ক্ষেত্রফল" else "Enter X, Y or capture GPS vertices using Shoelace formula"
    val methodAngles: String get() = if (isBn) "পদ্ধতি খ: বাহু + কোণ (Sides + Angles)" else "Method B: Side Lengths + Angles"
    val methodAnglesDesc: String get() = if (isBn) "বাহুর দৈর্ঘ্য এবং অভ্যন্তরীণ কোণ মেপে জ্যামিতিক পুনর্গঠন" else "Reconstruct polygon boundary using side lengths and angles"
    val methodAverageWarning: String get() = if (isBn) "কেবলমাত্র বাহুর মাপ দিয়ে কোনো বহুভুজের নিখুঁত ক্ষেত্রফল বের করা সম্ভব নয়। নিখুঁত ফলাফলের জন্য কর্ণ, কোণ বা স্থানাঙ্ক দিন।" else "Side lengths alone CANNOT uniquely determine polygon area. Provide diagonals, angles, or coordinates for exact area."

    val methodAverageTitle: String get() = if (isBn) "গড় পদ্ধতি (আনুমানিক)" else "Average (Gawd) Method (Approx)"
    val methodAverageNotice: String get() = if (isBn) "⚠️ সতর্কতা: এটি আনুমানিক হিসাব। বাস্তব ক্ষেত্রে জমিকর্তারা কর্ণ মেপে ত্রিভুজায়ন করেন।" else "⚠️ WARNING: This is an approximation. Real land surveys require diagonals or coordinates."

    val defaultUnit: String get() = if (isBn) "ডিফল্ট একক:" else "Default Unit:"
    val selectOutputUnit: String get() = if (isBn) "প্রধান আউটপুট একক:" else "Primary Output Unit:"
    val resultsTitle: String get() = if (isBn) "পরিমাপের ফলাফল" else "Measurement Results"
    val totalArea: String get() = if (isBn) "মোট জমির ক্ষেত্রফল" else "Total Land Area"
    val perimeter: String get() = if (isBn) "মোট সীমানা দৈর্ঘ্য (পরিসীমা)" else "Total Boundary Length (Perimeter)"
    val sidesCount: String get() = if (isBn) "বাহুর সংখ্যা:" else "Number of Sides:"
    val calculationType: String get() = if (isBn) "হিসাবের ধরন:" else "Calculation Type:"
    val exactBadge: String get() = if (isBn) "নিখুঁত জ্যামিতিক হিসাব" else "Exact Geometric Calculation"
    val approxBadge: String get() = if (isBn) "আনুমানিক হিসাব (সতর্কতা)" else "Approximate Calculation"

    val wbBreakdownTitle: String get() = if (isBn) "পশ্চিমবঙ্গ সনাতন খতিয়ান হিসাব:" else "West Bengal Land Unit Breakdown:"
    val otherUnitsTitle: String get() = if (isBn) "অন্যান্য এককে রূপান্তর:" else "Area in Other Common Units:"
    val polygonVisual: String get() = if (isBn) "জমির নকশা / আকৃতি প্রিভিউ" else "Land Plot Shape Preview"

    // Actions
    val next: String get() = if (isBn) "পরবর্তী ধাপ" else "Next"
    val back: String get() = if (isBn) "পূর্ববর্তী" else "Back"
    val calculate: String get() = if (isBn) "ক্ষেত্রফল হিসাব করুন" else "Calculate Area"
    val reset: String get() = if (isBn) "নতুন হিসাব" else "New Calculation"
    val save: String get() = if (isBn) "সংরক্ষণ করুন" else "Save Survey"
    val copy: String get() = if (isBn) "কপি করুন" else "Copy Results"
    val share: String get() = if (isBn) "শেয়ার করুন" else "Share"
    val exportPdf: String get() = if (isBn) "PDF ডাউনলোড" else "Export PDF"
    val addSide: String get() = if (isBn) "বাহু যোগ করুন (+)" else "Add Side (+)"
    val removeSide: String get() = if (isBn) "বাহু মুছুন (-)" else "Remove Side (-)"

    // History & Settings
    val tabCalculator: String get() = if (isBn) "ক্যালকুলেটর" else "Calculator"
    val tabHistory: String get() = if (isBn) "সংরক্ষিত হিসাব" else "Saved History"
    val tabSettings: String get() = if (isBn) "সেটিংস ও নিয়ম" else "Settings & Rules"

    // GPS & Tools
    val captureGpsPoint: String get() = if (isBn) "জিপিএস দিয়ে বর্তমান কোণা চিহ্নিত করুন" else "Capture GPS Location for Vertex"
    val gpsAccuracyNotice: String get() = if (isBn) "খোলা মাঠে জিপিএস দিয়ে সঠিক কোণা মাপুন" else "Use GPS in open ground for best accuracy"
    val clearHistory: String get() = if (isBn) "সমস্ত ইতিহাস মুছুন" else "Clear All History"
    val noHistory: String get() = if (isBn) "কোনো সংরক্ষিত হিসাব নেই" else "No saved land calculations yet"
    val edit: String get() = if (isBn) "সম্পাদনা" else "Edit"
    val delete: String get() = if (isBn) "মুছুন" else "Delete"
    val rename: String get() = if (isBn) "নাম পরিবর্তন" else "Rename"

    // Validation
    val errInvalidSide: String get() = if (isBn) "বাহুর দৈর্ঘ্য ০ এর চেয়ে বেশি হতে হবে" else "Side lengths must be positive numbers"
    val errInvalidSidesCount: String get() = if (isBn) "বাহুর সংখ্যা ৩ থেকে ১০০ এর মধ্যে হতে হবে" else "Side count must be between 3 and 100"
    val errSelfIntersecting: String get() = if (isBn) "ত্রুটি: সীমানা রেখা পরস্পরকে ছেদ করেছে (অবৈধ বহুভুজ)" else "Error: Polygon boundary self-intersects (Invalid polygon)"
    val errTriangleInequality: (Int) -> String = { tIdx ->
        if (isBn) "ত্রিভুজ ${LanguageManager.toBengaliDigits((tIdx + 1).toString())}-এ বাহুর অসমতা মান্য হয়নি (যেকোনো দুই বাহুর যোগফল তৃতীয় বাহুর চেয়ে বড় হতে হবে)"
        else "Triangle ${tIdx + 1} violates triangle inequality (sum of 2 sides must exceed 3rd side)"
    }
    val errClosureGap: (Double) -> String = { gap ->
        if (isBn) "সতর্কতা: বহুভুজের প্রান্তবিন্দু মেলেনি (ব্যবধান: ${String.format("%.2f", gap)} ফুট)"
        else "Warning: Polygon does not close cleanly (gap: ${String.format("%.2f", gap)} ft)"
    }
}
