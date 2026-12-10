package com.ascend.app.domain.parse

/** Maps a merchant or note to a fixed category name; null when nothing matches. */
object CategoryGuesser {
    private val KEYWORDS: Map<String, List<String>> = mapOf(
        "Food" to listOf(
            "zomato", "swiggy", "cafe", "chai", "tea", "coffee", "restaurant", "lunch", "dinner", "breakfast",
            "dominos", "mcdonalds", "kfc", "starbucks", "pizza", "biryani", "snacks", "uber eats", "dhaba",
        ),
        "Transport" to listOf(
            "uber", "ola", "rapido", "metro", "irctc", "petrol", "fuel", "diesel", "cab", "auto", "bus",
            "redbus", "fastag", "train", "namma yatri",
        ),
        "Rent" to listOf("rent", "landlord"),
        "Bills" to listOf(
            "airtel", "jio", "electricity", "bescom", "recharge", "wifi", "broadband", "bsnl", "vodafone",
            "postpaid", "tata power", "water bill", "gas bill",
        ),
        "Groceries" to listOf(
            "blinkit", "zepto", "bigbasket", "big basket", "dmart", "grocery", "groceries", "instamart",
            "vegetables", "milk", "jiomart",
        ),
        "Shopping" to listOf("amazon", "flipkart", "myntra", "ajio", "meesho", "nykaa"),
        "Health" to listOf(
            "pharmacy", "apollo", "1mg", "hospital", "medical", "doctor", "clinic", "medplus", "pharmeasy",
            "netmeds", "dentist",
        ),
        "Education" to listOf(
            "udemy", "coursera", "college", "fees", "book", "books", "tuition", "school", "unacademy", "byjus",
        ),
        "Entertainment" to listOf("bookmyshow", "pvr", "inox", "steam", "movie", "cinema", "playstation"),
        "Subscriptions" to listOf(
            "netflix", "spotify", "prime", "hotstar", "youtube premium", "icloud", "amazon prime", "subscription",
        ),
        "Salary" to listOf("salary", "payroll"),
        "Stipend" to listOf("stipend"),
        "Allowance" to listOf("allowance", "pocket money"),
        "Other income" to listOf("bonus", "interest", "dividend", "refund", "cashback", "freelance"),
    )

    private val MATCHERS: List<Pair<String, Regex>> = KEYWORDS.flatMap { (category, words) ->
        words.map { word -> category to Regex("""(?<![a-z0-9])${Regex.escape(word)}(?![a-z0-9])""") }
    }

    /** The longest matching keyword wins so "swiggy instamart" resolves to Groceries, not Food. */
    fun guess(merchantOrNote: String): String? {
        val text = merchantOrNote.lowercase()
        if (text.isBlank()) return null
        return MATCHERS
            .filter { (_, regex) -> regex.containsMatchIn(text) }
            .maxByOrNull { (_, regex) -> regex.pattern.length }
            ?.first
    }
}
