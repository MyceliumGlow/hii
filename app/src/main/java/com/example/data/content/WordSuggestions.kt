package com.example.data.content

object WordSuggestions {
    private val commonWords: List<String> = listOf(
        "the", "be", "to", "of", "and", "a", "in", "that", "have", "I", "it", "for", "not", "on", "with",
        "he", "as", "you", "do", "at", "this", "but", "his", "by", "from", "they", "we", "say", "her", "she",
        "or", "an", "will", "my", "one", "all", "would", "there", "their", "what", "so", "up", "out", "if",
        "about", "who", "get", "which", "go", "me", "when", "make", "can", "like", "time", "no", "just",
        "him", "know", "take", "people", "into", "year", "your", "good", "some", "could", "them", "see",
        "other", "than", "then", "now", "look", "only", "come", "its", "over", "think", "also", "back",
        "after", "use", "two", "how", "our", "work", "first", "well", "way", "even", "new", "want", "because",
        "any", "these", "give", "day", "most", "us", "hello", "hey", "thanks", "thank", "please", "sorry",
        "happy", "love", "heart", "great", "awesome", "amazing", "wonderful", "beautiful", "perfect",
        "cool", "nice", "yes", "yeah", "sure", "okay", "morning", "night", "today", "tomorrow", "tonight",
        "week", "month", "friend", "friends", "family", "home", "music", "phone", "keyboard", "theme",
        "translate", "translation", "translator", "language", "emoji", "clipboard", "pinboard", "custom",
        "customize", "color", "dynamic", "android", "pixel", "settings", "style", "font", "size", "dark",
        "light", "button", "typing", "swipe", "voice", "search", "message", "send", "reply", "meet",
        "meeting", "call", "email", "address", "coffee", "lunch", "dinner", "pizza", "food", "water",
        "party", "celebrate", "congrats", "birthday", "fire", "star", "sparkle", "rocket", "game", "play",
        "movie", "watch", "read", "book", "write", "notes", "list", "check", "done", "ready", "soon",
        "later", "maybe", "always", "never", "really", "very", "pretty", "super", "quick", "fast",
        "smooth", "clean", "simple", "smart", "modern", "design", "sound", "haptic", "vibration", "sleep",
        "tired", "excited", "laugh", "smile", "think", "idea", "working", "running", "walking", "travel",
        "flight", "plane", "car", "weather", "sunny", "rain", "cloud", "moon", "cat", "dog", "flower",
        "reference", "referencing", "private", "privacy", "secure", "offline", "keyboard", "better"
    )

    private val nextWordMap: Map<String, List<String>> = mapOf(
        "i" to listOf("am", "will", "love"),
        "thank" to listOf("you", "god", "you!"),
        "thanks" to listOf("so", "a", "again"),
        "good" to listOf("morning", "night", "idea"),
        "how" to listOf("are", "is", "about"),
        "are" to listOf("you", "we", "they"),
        "see" to listOf("you", "ya", "what"),
        "love" to listOf("this", "you", "it"),
        "on" to listOf("my", "the", "it"),
        "my" to listOf("way", "friend", "phone"),
        "let" to listOf("me", "us", "know"),
        "have" to listOf("a", "to", "fun"),
        "want" to listOf("to", "some", "more"),
        "going" to listOf("to", "out", "home"),
        "happy" to listOf("birthday", "to", "friday")
    )

    fun suggest(currentWord: String, previousWord: String, includeEmoji: Boolean): List<String> {
        val trimmed = currentWord.trim()
        val results = LinkedHashSet<String>()

        if (trimmed.isEmpty()) {
            val prev = previousWord.trim().lowercase().trimEnd('.', ',', '!', '?')
            nextWordMap[prev]?.let { results.addAll(it) }
            if (results.isEmpty()) {
                results.addAll(listOf("I", "The", "Hey"))
            }
            return results.take(3)
        }

        val lower = trimmed.lowercase()
        val isCapitalized = trimmed.firstOrNull()?.isUpperCase() == true
        val prefixMatches = commonWords
            .filter { it.lowercase().startsWith(lower) && !it.equals(trimmed, ignoreCase = true) }
            .sortedBy { it.length }
            .distinctBy { it.lowercase() }
            .take(3)
            .map { word ->
                if (isCapitalized && word.isNotEmpty()) {
                    word.replaceFirstChar { it.uppercase() }
                } else {
                    word
                }
            }

        results.add(trimmed)
        prefixMatches.firstOrNull()?.let { results.add(it) }
        val emojiMatch = if (includeEmoji) EmojiCatalog.suggestForWord(lower).firstOrNull() else null
        if (emojiMatch != null && prefixMatches.size < 2) {
            results.add(emojiMatch)
        } else {
            prefixMatches.drop(1).forEach { results.add(it) }
        }
        if (results.size < 3 && emojiMatch != null) {
            results.add(emojiMatch)
        }
        return results.take(3)
    }
}
