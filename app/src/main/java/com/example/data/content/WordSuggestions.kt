package com.example.data.content

import kotlin.math.abs

/**
 * High-speed local word prediction engine with:
 * - Frequency-ranked English lexicon (including common contractions & modern vocabulary)
 * - Next-word bigram prediction
 * - Transposition & single-edit typo autocorrection (e.g. "teh" -> "the", "helo" -> "hello")
 * - Case-preserving suggestions & contextual emoji hints
 */
object WordSuggestions {

    // Ordered roughly by everyday typing frequency so top matches always appear first
    private val rankedWords: List<String> = listOf(
        "the", "I", "to", "and", "a", "of", "in", "that", "is", "it", "you", "for", "on", "with", "be",
        "at", "this", "have", "from", "or", "by", "not", "but", "what", "all", "are", "we", "can", "my",
        "your", "so", "if", "will", "just", "me", "like", "do", "up", "out", "time", "get", "know", "about",
        "would", "there", "no", "good", "think", "see", "when", "they", "make", "one", "how", "more", "now",
        "go", "been", "has", "was", "were", "said", "an", "as", "he", "she", "him", "her", "his", "their",
        "our", "us", "them", "who", "which", "where", "why", "because", "could", "should", "need", "want",
        "really", "very", "also", "back", "after", "first", "well", "way", "even", "new", "any", "these",
        "those", "give", "take", "come", "look", "only", "over", "than", "then", "into", "some", "people",
        "day", "days", "week", "month", "year", "years", "today", "tomorrow", "tonight", "yesterday",
        "morning", "afternoon", "evening", "night", "right", "left", "down", "here", "always", "never",
        "maybe", "still", "again", "before", "while", "through", "between", "around", "under", "another",
        "something", "anything", "everything", "nothing", "someone", "anyone", "everyone", "please",
        "thank", "thanks", "sorry", "hello", "hey", "hi", "bye", "okay", "ok", "yes", "yeah", "yep",
        "sure", "fine", "great", "awesome", "amazing", "wonderful", "beautiful", "perfect", "nice", "cool",
        "love", "happy", "excited", "glad", "proud", "funny", "laugh", "smile", "tired", "sleep", "sleepy",
        "hungry", "busy", "ready", "done", "almost", "already", "actually", "probably", "definitely",
        "especially", "literally", "seriously", "totally", "honestly", "basically", "anyway", "though",
        "however", "without", "within", "during", "since", "until", "unless", "whether", "enough", "quite",
        "pretty", "super", "quick", "fast", "slow", "smooth", "clean", "simple", "smart", "modern", "better",
        "best", "worse", "worst", "bigger", "smaller", "closer", "longer", "faster", "easier", "harder",
        "friend", "friends", "family", "brother", "sister", "mother", "father", "mom", "dad", "home", "house",
        "room", "door", "window", "school", "class", "college", "work", "working", "office", "job", "team",
        "project", "meeting", "schedule", "call", "calling", "text", "texting", "message", "reply", "send",
        "sent", "email", "address", "number", "phone", "laptop", "computer", "screen", "app", "apps",
        "update", "version", "download", "upload", "install", "open", "close", "save", "saved", "delete",
        "deleted", "copy", "paste", "share", "search", "find", "found", "check", "checked", "settings",
        "theme", "themes", "color", "colors", "dynamic", "dark", "light", "style", "font", "size", "layout",
        "keyboard", "gboard", "typing", "type", "typed", "swipe", "voice", "translate", "translator",
        "translation", "language", "languages", "emoji", "emojis", "pinboard", "clipboard", "custom",
        "customize", "background", "image", "images", "photo", "photos", "picture", "gallery", "camera",
        "video", "music", "song", "songs", "movie", "movies", "show", "watch", "watching", "listen",
        "listening", "read", "reading", "book", "books", "write", "writing", "note", "notes", "list",
        "game", "games", "gaming", "play", "playing", "player", "score", "win", "won", "lose", "lost",
        "food", "eat", "eating", "breakfast", "lunch", "dinner", "snack", "coffee", "tea", "water", "drink",
        "pizza", "burger", "sushi", "pasta", "salad", "cake", "chocolate", "sweet", "fresh", "hot", "cold",
        "warm", "weather", "sunny", "rain", "raining", "cloud", "snow", "wind", "fire", "star", "stars",
        "moon", "earth", "space", "world", "city", "street", "road", "place", "places", "trip", "travel",
        "flight", "plane", "airport", "train", "bus", "car", "drive", "driving", "walk", "walking", "run",
        "running", "gym", "workout", "health", "sleep", "money", "price", "cost", "buy", "bought", "sell",
        "pay", "paid", "free", "store", "shop", "order", "ordered", "ship", "delivery", "wait", "waiting",
        "help", "question", "answer", "problem", "issue", "fix", "fixed", "works", "worked", "broken",
        "error", "test", "testing", "build", "built", "create", "created", "start", "started", "stop",
        "finish", "finished", "change", "changed", "remember", "forget", "forgot", "believe", "understand",
        "explain", "tell", "told", "ask", "asked", "try", "trying", "tried", "keep", "kept", "hold", "held",
        "leave", "left", "stay", "move", "moved", "bring", "brought", "put", "set", "let", "lets", "mean",
        "means", "might", "must", "shall", "seem", "seems", "feeling", "feel", "feels", "felt", "looks",
        "looked", "sound", "sounds", "thought", "knows", "known", "makes", "made", "takes", "took", "gives",
        "gave", "comes", "came", "goes", "going", "gone", "doing", "done", "having", "getting", "saying",
        "looking", "making", "coming", "thinking", "talking", "talk", "talked", "chat", "using", "used",
        "use", "needed", "needs", "wanted", "wants", "liked", "likes", "loved", "loves", "hate", "hated",
        "missing", "miss", "wish", "hope", "hopefully", "care", "trust", "dream", "idea", "ideas", "plan",
        "plans", "life", "mind", "heart", "soul", "peace", "luck", "lucky", "safe", "secure", "private",
        "privacy", "offline", "online", "network", "data", "local", "cache", "button", "buttons", "icon",
        "icons", "bar", "menu", "tab", "page", "card", "list", "grid", "row", "column", "top", "bottom",
        "center", "side", "corner", "round", "sharp", "blur", "opacity", "bright", "shadow", "border",
        "haptic", "vibration", "sound", "volume", "speed", "smoothly", "instant", "fast", "clean", "exact",
        "replica", "reference", "referencing", "awesome", "insane", "crazy", "wild", "huge", "tiny", "little",
        "whole", "half", "full", "empty", "ready", "true", "false", "real", "fake", "same", "different",
        "special", "normal", "default", "random", "favorite", "important", "possible", "impossible", "clear",
        "easy", "hard", "early", "late", "short", "long", "high", "low", "open", "shut", "alone", "together",
        "birthday", "party", "celebrate", "congrats", "holiday", "vacation", "weekend", "friday", "saturday",
        "sunday", "monday", "tuesday", "wednesday", "thursday", "january", "february", "march", "april",
        "may", "june", "july", "august", "september", "october", "november", "december",
        "cat", "dog", "bird", "fish", "bear", "lion", "tiger", "flower", "tree", "forest", "ocean", "beach",
        "mountain", "river", "sky", "night", "sunrise", "sunset", "art", "design", "drawing", "painting",
        "picture", "pictures", "wallpaper", "wallpapers", "nebula", "galaxy", "android", "pixel", "google",
        "github", "code", "coding", "developer", "receive", "received", "separate", "definitely", "occasionally",
        "necessary", "available", "tomorrow", "weird", "friend", "piece", "quiet", "quite",
        // Common contractions
        "don't", "can't", "won't", "didn't", "doesn't", "isn't", "aren't", "wasn't", "weren't",
        "haven't", "hasn't", "hadn't", "wouldn't", "couldn't", "shouldn't", "i'm", "i've", "i'll",
        "i'd", "you're", "you've", "you'll", "we're", "we've", "we'll", "they're", "they've", "it's",
        "that's", "there's", "here's", "what's", "who's", "let's", "he's", "she's"
    ).distinctBy { it.lowercase() }

    private val commonTypos: Map<String, String> = mapOf(
        "teh" to "the", "hte" to "the", "adn" to "and", "nad" to "and", "taht" to "that",
        "wiht" to "with", "wtih" to "with", "fro" to "for", "yu" to "you", "yuo" to "you",
        "youe" to "your", "yoru" to "your", "im" to "I'm", "dont" to "don't", "cant" to "can't",
        "wont" to "won't", "didnt" to "didn't", "doesnt" to "doesn't", "isnt" to "isn't",
        "arent" to "aren't", "wasnt" to "wasn't", "wouldnt" to "wouldn't", "couldnt" to "couldn't",
        "shouldnt" to "shouldn't", "ive" to "I've", "ill" to "I'll", "thats" to "that's",
        "youre" to "you're", "theyre" to "they're", "theres" to "there's", "whats" to "what's",
        "helo" to "hello", "hllo" to "hello", "giod" to "good", "goood" to "good",
        "thx" to "thanks", "thnks" to "thanks", "plz" to "please", "pls" to "please",
        "recieve" to "receive", "beleive" to "believe", "seperate" to "separate",
        "definately" to "definitely", "definetly" to "definitely", "wierd" to "weird",
        "freind" to "friend", "tommorow" to "tomorrow", "tomorow" to "tomorrow",
        "becuase" to "because", "beacuse" to "because", "bcuz" to "because",
        "untill" to "until", "realy" to "really", "alot" to "a lot", "peopel" to "people",
        "wrld" to "world", "abotu" to "about", "waht" to "what", "wht" to "what",
        "jsut" to "just", "knwo" to "know", "konw" to "know", "tihs" to "this",
        "ahve" to "have", "hvae" to "have", "mroe" to "more", "somethign" to "something",
        "keybord" to "keyboard", "kyboard" to "keyboard", "estetic" to "aesthetic",
        "estetics" to "aesthetics", "buold" to "build", "chose" to "choose"
    )

    private val nextWordMap: Map<String, List<String>> = mapOf(
        "i" to listOf("am", "think", "love"),
        "i'm" to listOf("going", "so", "not"),
        "i'll" to listOf("be", "do", "check"),
        "i've" to listOf("been", "never", "got"),
        "you" to listOf("are", "can", "know"),
        "you're" to listOf("right", "so", "the"),
        "thank" to listOf("you", "so", "god"),
        "thanks" to listOf("so", "for", "a"),
        "good" to listOf("morning", "night", "idea"),
        "great" to listOf("idea", "job", "work"),
        "how" to listOf("are", "is", "about"),
        "what" to listOf("do", "is", "about"),
        "are" to listOf("you", "we", "they"),
        "do" to listOf("you", "not", "it"),
        "don't" to listOf("know", "worry", "think"),
        "can" to listOf("you", "we", "I"),
        "can't" to listOf("wait", "believe", "find"),
        "will" to listOf("be", "you", "do"),
        "see" to listOf("you", "what", "if"),
        "love" to listOf("this", "you", "it"),
        "on" to listOf("my", "the", "your"),
        "in" to listOf("the", "my", "a"),
        "to" to listOf("the", "be", "make"),
        "for" to listOf("the", "you", "me"),
        "my" to listOf("way", "friend", "phone"),
        "let" to listOf("me", "us", "know"),
        "have" to listOf("a", "to", "fun"),
        "want" to listOf("to", "some", "more"),
        "going" to listOf("to", "home", "out"),
        "happy" to listOf("birthday", "to", "for"),
        "sorry" to listOf("for", "about", "I"),
        "sounds" to listOf("good", "great", "like"),
        "looks" to listOf("good", "great", "like"),
        "that's" to listOf("awesome", "true", "why"),
        "it's" to listOf("a", "not", "so"),
        "right" to listOf("now", "here", "away"),
        "next" to listOf("week", "time", "month"),
        "just" to listOf("like", "wanted", "got"),
        "make" to listOf("it", "sure", "a")
    )

    private val wordFrequencyIndex: Map<String, Int> =
        rankedWords.withIndex().associate { (idx, word) -> word.lowercase() to idx }

    fun suggest(currentWord: String, previousWord: String, includeEmoji: Boolean): List<String> {
        val trimmed = currentWord.trim()
        if (trimmed.isEmpty()) {
            val prev = previousWord.trim().lowercase().trimEnd('.', ',', '!', '?', ';', ':')
            val next = nextWordMap[prev]
            return if (!next.isNullOrEmpty()) next.take(3) else listOf("I", "The", "Hey")
        }

        val lower = trimmed.lowercase()
        val isAllCaps = trimmed.length > 1 && trimmed.all { it.isUpperCase() }
        val isCapitalized = trimmed.firstOrNull()?.isUpperCase() == true

        fun applyCase(word: String): String = when {
            isAllCaps -> word.uppercase()
            isCapitalized && word.isNotEmpty() -> word.replaceFirstChar { it.uppercase() }
            else -> word
        }

        // 1. Direct typo dictionary match (highest priority center slot!)
        val typoFix = commonTypos[lower]?.let(::applyCase)

        // 2. Prefix completion ranked by frequency index + shortness
        val prefixMatches = rankedWords
            .asSequence()
            .filter { it.lowercase().startsWith(lower) && !it.equals(trimmed, ignoreCase = true) }
            .sortedBy { (wordFrequencyIndex[it.lowercase()] ?: 9999) + (it.length - lower.length) * 35 }
            .map(::applyCase)
            .take(4)
            .toList()

        // 3. Edit-distance-1 / transposition fallback if few prefix matches
        val fuzzyMatch = if (typoFix == null && prefixMatches.isEmpty() && lower.length >= 3) {
            rankedWords
                .asSequence()
                .filter { abs(it.length - lower.length) <= 1 && isOneEditOrTransposition(lower, it.lowercase()) }
                .minByOrNull { wordFrequencyIndex[it.lowercase()] ?: 9999 }
                ?.let(::applyCase)
        } else null

        val emojiMatch = if (includeEmoji) EmojiCatalog.suggestForWord(lower).firstOrNull() else null

        val results = LinkedHashSet<String>()
        // Left slot: typed word (so user can always tap literal input)
        results.add(trimmed)

        // Center slot: best correction or top frequency prefix completion (Gboard standard!)
        val primarySuggestion = typoFix ?: prefixMatches.firstOrNull() ?: fuzzyMatch
        if (primarySuggestion != null) results.add(primarySuggestion)

        // Right slot: contextual emoji (when exact/strong match) OR second prefix match
        if (emojiMatch != null && (wordFrequencyIndex.containsKey(lower) || prefixMatches.isEmpty())) {
            results.add(emojiMatch)
        } else {
            prefixMatches.forEach { if (results.size < 3) results.add(it) }
        }
        if (results.size < 3 && emojiMatch != null) results.add(emojiMatch)
        if (results.size < 3 && fuzzyMatch != null) results.add(fuzzyMatch)

        return results.take(3)
    }

    private fun isOneEditOrTransposition(a: String, b: String): Boolean {
        if (a == b) return false
        val lenA = a.length
        val lenB = b.length
        if (lenA == lenB) {
            var diffs = 0
            var firstDiff = -1
            for (i in 0 until lenA) {
                if (a[i] != b[i]) {
                    diffs++
                    if (diffs == 1) firstDiff = i
                    else if (diffs == 2) {
                        // Adjacent transposition (e.g. "teh" vs "the")
                        if (i == firstDiff + 1 && a[firstDiff] == b[i] && a[i] == b[firstDiff]) {
                            continue
                        } else return false
                    } else return false
                }
            }
            return diffs in 1..2
        }
        val shorter = if (lenA < lenB) a else b
        val longer = if (lenA < lenB) b else a
        var i = 0
        var j = 0
        var skipped = false
        while (i < shorter.length && j < longer.length) {
            if (shorter[i] == longer[j]) {
                i++
                j++
            } else {
                if (skipped) return false
                skipped = true
                j++
            }
        }
        return true
    }
}
