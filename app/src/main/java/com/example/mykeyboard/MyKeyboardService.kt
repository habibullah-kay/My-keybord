
package com.example.mykeyboard

import android.annotation.SuppressLint
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MyKeyboardService : InputMethodService() {

    private var isBangla = true
    private var isUpperCase = false
    private var isSymbolMode = false
    private var isDataLoaded = false
    private var isSensitiveField = false

    private var keyContainers: List<View> = emptyList()
    private var mainTexts: List<TextView> = emptyList()
    private var subTexts: List<TextView> = emptyList()
    private var spaceButton: Button? = null
    private var lastWasSpaceButton = false
    private var dariButton: Button? = null
    private var symButton: Button? = null
    private var suggestionContainer: LinearLayout? = null

    private val wordCounts = mutableMapOf<String, Int>()
    private val bigramCounts = mutableMapOf<String, Int>()
    private val phraseCounts = mutableMapOf<String, Int>()
    private var lastCommittedWord: String? = null

    private val deleteHandler = Handler(Looper.getMainLooper())
    private val deleteRunnable = object : Runnable {
        override fun run() {
            deleteOneChar()
            safeUpdateSuggestions()
            deleteHandler.postDelayed(this, 60)
        }
    }

    private val baseBanglaWords = listOf(
        "আমি", "আমরা", "আপনি", "আমার", "আমাদের", "আজ", "আগামীকাল", "আসা", "আলো",
        "কথা", "কাজ", "কী", "কি", "করে", "করুন", "কিবোর্ড", "খবর", "খুব", "খাবার",
        "গেল", "গেছে", "ঘর", "চলে", "চলুন", "ছবি", "জন্য", "জানি", "জীবন",
        "ঠিক", "তাই", "তুমি", "তোমার", "তখন", "থেকে", "থাকুন", "দিন", "দেখা",
        "ধন্যবাদ", "নতুন", "নাম", "নিয়ে", "না", "পড়া", "পারি", "পারবেন", "প্রভাত",
        "ভালো", "ভালোবাসা", "মন", "মানুষ", "মতো", "যাবো", "যেতে", "রাত", "লাগে",
        "লেখা", "লিখুন", "সব", "সময়", "সকাল", "সাথে", "হবে", "হয়েছে", "হয়"
    )

    private val baseEnglishWords = listOf(
        "about", "after", "again", "all", "always", "and", "are", "because",
        "been", "before", "best", "better", "but", "call", "can", "come",
        "could", "day", "did", "do", "down", "even", "find", "first",
        "for", "from", "get", "give", "go", "good", "great", "have",
        "he", "hello", "help", "her", "here", "him", "his", "how",
        "if", "in", "into", "is", "it", "just", "keyboard", "know",
        "like", "little", "look", "make", "man", "many", "may", "me",
        "more", "most", "my", "new", "no", "not", "now", "of",
        "on", "one", "only", "or", "other", "our", "out", "over",
        "people", "please", "say", "see", "she", "so", "some", "take",
        "than", "that", "the", "their", "them", "then", "there", "these",
        "they", "thing", "think", "this", "time", "to", "two", "up",
        "us", "use", "very", "want", "way", "we", "well", "what",
        "when", "which", "who", "will", "with", "work", "would", "year",
        "yes", "you", "your"
    )

    // প্রভাত কিবোর্ডের ধারাবাহিকতা
    private val probhatLower = listOf(
        "দ", "ূ", "ী", "র", "ট", "এ", "ু", "ি", "ও", "প", "ে", "ো",
        "া", "স", "ড", "ত", "গ", "হ", "জ", "ক", "ল",
        "য়", "শ", "চ", "আ", "ব", "ন", "ম", "ৃ", "্"
    )

    // প্রভাত লংপ্রেস ও শিফট
    private val probhatUpper = listOf(
        "ধ", "ঊ", "ঈ", "ড়", "ঠ", "ঐ", "উ", "ই", "ঔ", "ফ", "ৈ", "ৌ",
        "অ", "ষ", "ঢ", "থ", "ঘ", "ঃ", "ঝ", "খ", "ং",
        "্য", "ঢ়", "ছ", "ঋ", "ভ", "ণ", "ঙ", "ৃ", "ঁ"
    )

    // ইংরেজি লেআউট — ২৬টি অক্ষর
    private val englishLower = listOf(
        "q", "w", "e", "r", "t", "y", "u", "i", "o", "p",
        "a", "s", "d", "f", "g", "h", "j", "k", "l",
        "z", "x", "c", "v", "b", "n", "m"
    )

    // ইংরেজি শিফট — বড় হাতের ২৬টি অক্ষর
    private val englishUpper = listOf(
        "Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P",
        "A", "S", "D", "F", "G", "H", "J", "K", "L",
        "Z", "X", "C", "V", "B", "N", "M"
    )

    // ইংরেজি লং-প্রেস
    private val englishLongPress = listOf(
        "1", "2", "3", "4", "5", "6", "7", "8", "9", "0",
        "@", "#", "&", "*", "-", ":", "/", "(", ")",
        "", "", "", "", "'", "!", "?"
    )

    // বাংলা সিম্বল মোড
    private val banglaSymbolLower = listOf(
        "১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯", "০", "৳", "%",
        "+", "-", "*", "/", "=", "(", ")", "[", "]",
        "!", "@", "#", "$", "&", "?", ":", ";"
    )

    // বাংলা সিম্বল মোড Shift ও Long-Press
    private val banglaSymbolUpper = listOf(
        "~", "`", "|", "•", "√", "π", "÷", "×", "¶", "∆", "£", "¢",
        "^", "_", "\\", "{", "}", "<", ">", "«", "»",
        "¡", "€", "¥", "§", "™", "¿", "\"", "'"
    )

    // ইংরেজি সিম্বল মোড
    private val englishSymbolLower = listOf(
        "1", "2", "3", "4", "5", "6", "7", "8", "9", "0",
        "@", "#", "&", "*", "-", ":", "/", "(", ")",
        "", "", "", "", "'", "!", "?", "", "", "", ""
    )

    // ইংরেজি সিম্বল মোড Shift ও Long-Press
    private val englishSymbolUpper = listOf(
        "1", "2", "3", "4", "5", "6", "7", "8", "9", "0",
        "@", "#", "&", "*", "-", ":", "/", "(", ")",
        "", "", "", "", "'", "!", "?", "", "", "", ""
    )

    private fun isSensitiveEditor(info: EditorInfo?): Boolean {
        if (info == null) return false

        val inputType = info.inputType
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        val cls = inputType and InputType.TYPE_MASK_CLASS

        val isPasswordVariation =
            variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
            variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD

        val noSuggestions =
            (inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0

        val isPinOrNumberPassword =
            cls == InputType.TYPE_CLASS_NUMBER &&
            variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD

        return isPasswordVariation || isPinOrNumberPassword || noSuggestions
    }

    private fun pasteFromClipboard() {
        try {
            val clipboard =
                getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return

            val clipText = clipboard.primaryClip
                ?.getItemAt(0)
                ?.coerceToText(this)
                ?.toString()

            if (!clipText.isNullOrEmpty()) {
                currentInputConnection?.commitText(clipText, 1)
                safeUpdateSuggestions()
            }
        } catch (_: Exception) {
        }
    }

    private fun getBackspaceHoldDelay(): Long {
        return try {
            val prefs = getSharedPreferences(
                MainActivity.PREFS_NAME,
                Context.MODE_PRIVATE
            )
            val saved = prefs.getInt(
                MainActivity.KEY_BACKSPACE_DELAY,
                MainActivity.DEFAULT_DELAY
            )
            saved.coerceIn(
                MainActivity.MIN_DELAY,
                MainActivity.MIN_DELAY + 650
            ).toLong()
        } catch (_: Exception) {
            MainActivity.DEFAULT_DELAY.toLong()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreateInputView(): View {
        val view = layoutInflater.inflate(R.layout.keyboard_my, null)

        suggestionContainer = view.findViewById(R.id.suggestionContainer)

        view.findViewById<ImageButton>(R.id.btnKeyboardIcon)?.setOnClickListener {
            try {
                val intent = Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                startActivity(intent)
            } catch (_: Exception) {
            }
        }

        view.findViewById<ImageButton>(R.id.btnClipboardIcon)?.setOnClickListener {
            try {
                it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            } catch (_: Exception) {
            }
            pasteFromClipboard()
        }

        val ids = listOf(
            R.id.k_1, R.id.k_2, R.id.k_3, R.id.k_4, R.id.k_5, R.id.k_6,
            R.id.k_7, R.id.k_8, R.id.k_9, R.id.k_10, R.id.k_11, R.id.k_12,
            R.id.k_13, R.id.k_14, R.id.k_15, R.id.k_16, R.id.k_17, R.id.k_18,
            R.id.k_19, R.id.k_20, R.id.k_21,
            R.id.k_22, R.id.k_23, R.id.k_24, R.id.k_25, R.id.k_26, R.id.k_27,
            R.id.k_28, R.id.k_29, R.id.k_30
        )

        val containers = mutableListOf<View>()
        val mains = mutableListOf<TextView>()
        val subs = mutableListOf<TextView>()

        for (id in ids) {
            val itemView = view.findViewById<View>(id)
            val tvM = itemView?.findViewById<TextView>(R.id.tvMain)
            val tvS = itemView?.findViewById<TextView>(R.id.tvSub)

            if (itemView != null && tvM != null && tvS != null) {
                containers.add(itemView)
                mains.add(tvM)
                subs.add(tvS)
            }
        }

        keyContainers = containers
        mainTexts = mains
        subTexts = subs

        spaceButton = view.findViewById(R.id.k_space)
        dariButton = view.findViewById(R.id.k_dari)
        symButton = view.findViewById(R.id.k_sym)

        // সাধারণ কী-ইনপুট: সব অক্ষর সরাসরি ইনপুট হবে
        for (i in keyContainers.indices) {
            val container = keyContainers[i]

            container.setOnClickListener {
                if (i < mainTexts.size && container.visibility == View.VISIBLE) {
                    val charToCommit = mainTexts[i].text.toString()

                    if (charToCommit.isNotEmpty()) {
                        if (!lastWasSpaceButton) {
                            try {
                                val before = currentInputConnection
                                    ?.getTextBeforeCursor(2, 0)?.toString() ?: ""
                                if (before.length == 2 && before[1] == ' ' &&
                                    (before[0] == 'ু' || before[0] == 'ূ')
                                ) {
                                    currentInputConnection?.deleteSurroundingText(1, 0)
                                }
                            } catch (_: Exception) {
                            }
                        }
                        lastWasSpaceButton = false

                        currentInputConnection?.commitText(charToCommit, 1)

                        // DEBUG: কমিটের ২০০ms পরে কার্সরের আগের অক্ষরগুলোর কোড দেখাবে
                        deleteHandler.postDelayed({
                            val t = currentInputConnection
                                ?.getTextBeforeCursor(6, 0)?.toString() ?: "null"
                            Toast.makeText(
                                this@MyKeyboardService,
                                t.map { it.code.toString(16) }.joinToString(" "),
                                Toast.LENGTH_SHORT
                            ).show()
                        }, 200)

                        if (charToCommit == "ু" || charToCommit == "ূ") {
                            removeStraySpace()
                            deleteHandler.postDelayed({ removeStraySpace() }, 60)
                        }

                        if (isUpperCase) {
                            isUpperCase = false
                            refreshKeys()
                        }

                        safeUpdateSuggestions()
                    }
                }
            }

            container.setOnLongClickListener {
                if (i < subTexts.size && container.visibility == View.VISIBLE) {
                    val shiftChar = subTexts[i].text.toString()

                    if (shiftChar.isNotEmpty()) {
                        try {
                            it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        } catch (_: Exception) {
                        }

                        currentInputConnection?.commitText(shiftChar, 1)

                        if (isUpperCase) {
                            isUpperCase = false
                            refreshKeys()
                        }

                        safeUpdateSuggestions()
                    }
                }
                true
            }
        }

        view.findViewById<Button>(R.id.k_shift)?.setOnClickListener {
            isUpperCase = !isUpperCase
            refreshKeys()
        }

        symButton?.setOnClickListener {
            isSymbolMode = !isSymbolMode
            isUpperCase = false
            refreshKeys()
            safeUpdateSuggestions()
        }

        view.findViewById<Button>(R.id.k_lang)?.setOnClickListener {
            isBangla = !isBangla
            isSymbolMode = false
            isUpperCase = false
            refreshKeys()
            safeUpdateSuggestions()
        }

        view.findViewById<Button>(R.id.k_comma)?.setOnClickListener {
            recordCurrentWordBeforeBoundary(endSentence = false)
            currentInputConnection?.commitText(",", 1)
            safeUpdateSuggestions()
        }

        dariButton?.setOnClickListener {
            val symbol = dariButton?.text?.toString() ?: "।"
            recordCurrentWordBeforeBoundary(endSentence = true)
            currentInputConnection?.commitText(symbol, 1)
            safeUpdateSuggestions()
        }

        spaceButton?.setOnClickListener {
            recordCurrentWordBeforeBoundary(endSentence = false)
            lastWasSpaceButton = true
            currentInputConnection?.commitText(" ", 1)
            safeUpdateSuggestions()
        }

        view.findViewById<Button>(R.id.k_del)?.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    v.isPressed = true
                    deleteOneChar()
                    safeUpdateSuggestions()

                    val holdDelay = getBackspaceHoldDelay()
                    deleteHandler.removeCallbacks(deleteRunnable)
                    deleteHandler.postDelayed(deleteRunnable, holdDelay)
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.isPressed = false
                    deleteHandler.removeCallbacks(deleteRunnable)
                    safeUpdateSuggestions()
                    true
                }

                else -> false
            }
        }

        view.findViewById<Button>(R.id.k_enter)?.setOnClickListener {
            recordCurrentWordBeforeBoundary(endSentence = true)

            val ic = currentInputConnection
            if (ic != null) {
                ic.sendKeyEvent(
                    KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER)
                )
                ic.sendKeyEvent(
                    KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER)
                )
            }

            safeUpdateSuggestions()
        }

        refreshKeys()

        view.post {
            if (!isDataLoaded) {
                loadLearnedData()
                isDataLoaded = true
            }
            safeUpdateSuggestions()
        }

        return view
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)

        isSensitiveField = isSensitiveEditor(info)

        if (isSensitiveField) {
            lastCommittedWord = null
            suggestionContainer?.removeAllViews()
        } else {
            safeUpdateSuggestions()
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        deleteHandler.removeCallbacks(deleteRunnable)
        isSensitiveField = false
        lastCommittedWord = null
        suggestionContainer?.removeAllViews()
        super.onFinishInputView(finishingInput)
    }

    override fun onDestroy() {
        deleteHandler.removeCallbacks(deleteRunnable)
        super.onDestroy()
    }

    private fun safeUpdateSuggestions() {
        try {
            updateSuggestions()
        } catch (_: Exception) {
        }
    }

    private fun recordCurrentWordBeforeBoundary(endSentence: Boolean) {
        if (isSensitiveField || isSensitiveEditor(currentInputEditorInfo)) {
            lastCommittedWord = null
            return
        }

        try {
            val beforeText =
                currentInputConnection?.getTextBeforeCursor(120, 0)?.toString() ?: return

            if (beforeText.isEmpty() || beforeText.last().isWhitespace()) {
                if (endSentence) {
                    recordPhraseFromText(beforeText)
                    lastCommittedWord = null
                }
                return
            }

            val token = beforeText.takeLastWhile { !it.isWhitespace() }
                .trim(',', '.', '।', '!', '?', ';', ':', '"', '\'', '(', ')', '[', ']')

            if (token.isNotEmpty()) {
                wordCounts[token] = (wordCounts[token] ?: 0) + 1

                val prev = lastCommittedWord
                if (!prev.isNullOrEmpty()) {
                    val pairKey = "$prev|$token"
                    bigramCounts[pairKey] = (bigramCounts[pairKey] ?: 0) + 1
                }

                lastCommittedWord = token
            }

            if (endSentence) {
                val boundary = if (dariButton?.text?.toString() == "।") "।" else "."
                recordPhraseFromText(beforeText + boundary)
                lastCommittedWord = null
            }

            saveLearnedData()
        } catch (_: Exception) {
        }
    }

    private fun recordPhraseFromText(textWithBoundary: String) {
        if (isSensitiveField) return

        val cleaned = textWithBoundary.trim()
        if (cleaned.isEmpty()) return

        val lastClause = cleaned
            .split('।', '.', '!', '?', '\n')
            .lastOrNull { it.isNotBlank() }
            ?.trim()
            ?.replace(Regex("\\s+"), " ")
            ?: return

        if (lastClause.contains(" ") && lastClause.length >= 6) {
            phraseCounts[lastClause] = (phraseCounts[lastClause] ?: 0) + 1
        }
    }

    private fun getCurrentPrefix(): String {
        if (isSensitiveField) return ""

        val beforeText =
            currentInputConnection?.getTextBeforeCursor(40, 0)?.toString() ?: return ""

        if (beforeText.isEmpty() || beforeText.last().isWhitespace()) return ""

        val lastToken = beforeText.takeLastWhile { !it.isWhitespace() }
        return lastToken.trimStart('"', '\'', '(', '[', ',', '.', '।', '!', '?')
    }

    private fun getSentenceStartPrefix(): String {
        if (isSensitiveField) return ""

        val beforeText =
            currentInputConnection?.getTextBeforeCursor(80, 0)?.toString() ?: return ""

        val clause = beforeText.split('।', '.', '!', '?', '\n').lastOrNull() ?: return ""
        return clause.trimStart()
    }

    private fun getNextBigramCandidates(prevWord: String?): List<String> {
        if (isSensitiveField || prevWord.isNullOrEmpty()) return emptyList()

        val prefix = "$prevWord|"

        return bigramCounts.entries
            .filter { it.key.startsWith(prefix) && it.value >= 2 }
            .sortedByDescending { it.value }
            .mapNotNull {
                it.key.removePrefix(prefix).takeIf { next -> next.isNotEmpty() }
            }
    }

    private fun getFrequentPhraseMatches(startPrefix: String): List<String> {
        if (isSensitiveField || startPrefix.isEmpty()) return emptyList()

        return phraseCounts.entries
            .filter {
                it.value > 10 &&
                it.key.startsWith(startPrefix, ignoreCase = true) &&
                it.key.length > startPrefix.length
            }
            .sortedByDescending { it.value }
            .map { it.key }
    }

    private fun updateSuggestions() {
        val container = suggestionContainer ?: return
        container.removeAllViews()

        if (isSymbolMode || isSensitiveField || isSensitiveEditor(currentInputEditorInfo)) {
            return
        }

        val wordPrefix = getCurrentPrefix()
        val sentencePrefix = getSentenceStartPrefix()
        val baseWords = if (isBangla) baseBanglaWords else baseEnglishWords

        val phraseMatches = getFrequentPhraseMatches(sentencePrefix)

        val bigramMatches = getNextBigramCandidates(lastCommittedWord)
            .filter {
                wordPrefix.isEmpty() || it.startsWith(wordPrefix, ignoreCase = true)
            }

        val allKnownWords = (wordCounts.keys + baseWords).distinct()

        val rankedByFrequency = allKnownWords.sortedWith(
            compareByDescending<String> { wordCounts[it] ?: 0 }
                .thenBy { it.length }
        )

        val wordMatches = if (wordPrefix.isEmpty()) {
            rankedByFrequency.take(8)
        } else {
            val lowerPrefix = wordPrefix.lowercase()

            val startsWithFreq = rankedByFrequency.filter {
                it.lowercase().startsWith(lowerPrefix)
            }

            val containsFreq = rankedByFrequency.filter {
                !it.lowercase().startsWith(lowerPrefix) &&
                it.lowercase().contains(lowerPrefix)
            }

            (startsWithFreq + containsFreq).distinct().take(8)
        }

        val combinedItems = mutableListOf<Pair<String, Boolean>>()

        for (phrase in phraseMatches.take(3)) {
            if (combinedItems.none { it.first == phrase }) {
                combinedItems.add(phrase to true)
            }
        }

        for (bg in bigramMatches.take(3)) {
            if (combinedItems.none { it.first == bg }) {
                combinedItems.add(bg to false)
            }
        }

        for (w in wordMatches) {
            if (combinedItems.size >= 9) break

            if (combinedItems.none { it.first == w }) {
                combinedItems.add(w to false)
            }
        }

        if (wordPrefix.isNotEmpty() &&
            combinedItems.none { it.first.equals(wordPrefix, ignoreCase = true) }
        ) {
            combinedItems.add(0, wordPrefix to false)
        }

        for ((itemText, isPhrase) in combinedItems) {
            val chip = TextView(this).apply {
                text = if (isPhrase) "★ $itemText" else itemText
                textSize = 14f

                setTextColor(
                    if (isPhrase) Color.parseColor("#1E3A8A")
                    else Color.parseColor("#111827")
                )

                gravity = Gravity.CENTER
                setPadding(dp(12), dp(4), dp(12), dp(4))

                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(14).toFloat()

                    setColor(
                        if (isPhrase) Color.parseColor("#DBEAFE")
                        else Color.parseColor("#E5E7EB")
                    )
                }

                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginEnd = dp(6)
                }

                layoutParams = params

                setOnClickListener {
                    if (isPhrase) {
                        applyFullPhrase(itemText)
                    } else {
                        applyWordSuggestion(itemText)
                    }
                }
            }

            container.addView(chip)
        }
    }

    private fun applyWordSuggestion(word: String) {
        if (isSensitiveField) return

        try {
            val ic = currentInputConnection ?: return
            val currentPrefix = getCurrentPrefix()

            ic.beginBatchEdit()

            if (currentPrefix.isNotEmpty()) {
                ic.deleteSurroundingText(currentPrefix.length, 0)
            }

            ic.commitText("$word ", 1)
            ic.endBatchEdit()

            wordCounts[word] = (wordCounts[word] ?: 0) + 1

            val prev = lastCommittedWord
            if (!prev.isNullOrEmpty()) {
                val pairKey = "$prev|$word"
                bigramCounts[pairKey] = (bigramCounts[pairKey] ?: 0) + 1
            }

            lastCommittedWord = word
            saveLearnedData()
            safeUpdateSuggestions()
        } catch (_: Exception) {
        }
    }

    private fun applyFullPhrase(phrase: String) {
        if (isSensitiveField) return

        try {
            val ic = currentInputConnection ?: return
            val sentencePrefix = getSentenceStartPrefix()

            ic.beginBatchEdit()

            if (sentencePrefix.isNotEmpty()) {
                ic.deleteSurroundingText(sentencePrefix.length, 0)
            }

            ic.commitText("$phrase ", 1)
            ic.endBatchEdit()

            phraseCounts[phrase] = (phraseCounts[phrase] ?: 0) + 1
            lastCommittedWord = phrase.substringAfterLast(" ").takeIf { it.isNotEmpty() }

            saveLearnedData()
            safeUpdateSuggestions()
        } catch (_: Exception) {
        }
    }

    private fun saveLearnedData() {
        if (isSensitiveField) return

        try {
            val prefs = getSharedPreferences(
                "keyboard_smart_dict",
                Context.MODE_PRIVATE
            )

            val wordStr = wordCounts.entries.joinToString(";;") {
                "${it.key}::${it.value}"
            }

            val bigramStr = bigramCounts.entries.joinToString(";;") {
                "${it.key}::${it.value}"
            }

            val phraseStr = phraseCounts.entries.joinToString(";;") {
                "${it.key}::${it.value}"
            }

            prefs.edit()
                .putString("words", wordStr)
                .putString("bigrams", bigramStr)
                .putString("phrases", phraseStr)
                .apply()
        } catch (_: Exception) {
        }
    }

    private fun loadLearnedData() {
        try {
            val prefs = getSharedPreferences(
                "keyboard_smart_dict",
                Context.MODE_PRIVATE
            )

            parseMap(prefs.getString("words", ""), wordCounts)
            parseMap(prefs.getString("bigrams", ""), bigramCounts)
            parseMap(prefs.getString("phrases", ""), phraseCounts)
        } catch (_: Exception) {
        }
    }

    private fun parseMap(raw: String?, target: MutableMap<String, Int>) {
        target.clear()

        if (raw.isNullOrEmpty()) return

        for (entry in raw.split(";;")) {
            val idx = entry.lastIndexOf("::")

            if (idx > 0) {
                val k = entry.substring(0, idx)
                val v = entry.substring(idx + 2).toIntOrNull()

                if (k.isNotEmpty() && v != null) {
                    target[k] = v
                }
            }
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun refreshKeys() {
        val lowerList: List<String>
        val subOrUpperList: List<String>

        if (isSymbolMode) {
            if (isBangla) {
                lowerList = banglaSymbolLower
                subOrUpperList = banglaSymbolUpper
            } else {
                lowerList = englishSymbolLower
                subOrUpperList = englishSymbolUpper
            }
        } else if (isBangla) {
            lowerList = probhatLower
            subOrUpperList = probhatUpper
        } else {
            lowerList = englishLower
            subOrUpperList = englishLongPress
        }

        val activeCount = minOf(lowerList.size, subOrUpperList.size)

        for (i in keyContainers.indices) {
            if (i < activeCount && i < mainTexts.size && i < subTexts.size) {
                keyContainers[i].visibility = View.VISIBLE

                if (!isSymbolMode && !isBangla && isUpperCase && i < englishUpper.size) {
                    mainTexts[i].text = englishUpper[i]
                    subTexts[i].text = subOrUpperList[i]
                } else if (isUpperCase && (isSymbolMode || isBangla)) {
                    mainTexts[i].text = subOrUpperList[i]
                    subTexts[i].text = lowerList[i]
                } else {
                    mainTexts[i].text = lowerList[i]
                    subTexts[i].text = subOrUpperList[i]
                }
            } else if (i < keyContainers.size) {
                keyContainers[i].visibility = View.GONE
            }
        }

        symButton?.text = if (isSymbolMode) {
            if (isBangla) "কখগ" else "ABC"
        } else {
            "১২৩"
        }

        spaceButton?.text = when {
            isSymbolMode && isBangla -> "বাংলা সংখ্যা ও চিহ্ন"
            isSymbolMode && !isBangla -> "English Symbols"
            isBangla -> "প্রভাত"
            else -> "English"
        }

        dariButton?.text = if (isBangla) "।" else "."
    }

    private fun removeStraySpace() {
        try {
            val ic = currentInputConnection ?: return
            if (ic.getTextBeforeCursor(1, 0)?.toString() == " ") {
                ic.deleteSurroundingText(1, 0)
            }
        } catch (_: Exception) {
        }
    }

    private fun deleteOneChar() {
        try {
            val ic = currentInputConnection ?: return
            val selectedText = ic.getSelectedText(0)

            if (selectedText.isNullOrEmpty()) {
                ic.deleteSurroundingText(1, 0)
            } else {
                ic.commitText("", 1)
            }
        } catch (_: Exception) {
        }
    }
}
