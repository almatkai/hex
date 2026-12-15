package ly.anoma.hex.floating

import android.graphics.Rect
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import ly.anoma.hex.speech.DictationLanguage
import java.util.Locale

/** The language a keyboard shows on its own keys, for one that never tells Android which it types (Yandex's
 * multilingual keyboard says "mul" in every language): its space bar's "English", "Русский", "Қазақша"… Only the
 * keyboard's lower rows are read, never its suggestion strip, so a suggested word can't pass for the language. */
internal object KeyboardLabel {
    private const val MAX_NODES = 400

    private val names: Map<String, DictationLanguage> = buildMap {
        DictationLanguage.entries.forEach { put(it.label.lowercase(Locale.ROOT), it); put(it.code, it) }
        // Their English names, and Russian ones, as keyboards set in those languages show them.
        listOf(
            "english" to DictationLanguage.English, "английский" to DictationLanguage.English,
            "spanish" to DictationLanguage.Spanish, "испанский" to DictationLanguage.Spanish,
            "german" to DictationLanguage.German, "немецкий" to DictationLanguage.German,
            "norwegian" to DictationLanguage.Norwegian, "norsk bokmål" to DictationLanguage.Norwegian,
            "норвежский" to DictationLanguage.Norwegian, "nb" to DictationLanguage.Norwegian,
            "french" to DictationLanguage.French, "французский" to DictationLanguage.French,
            "italian" to DictationLanguage.Italian, "итальянский" to DictationLanguage.Italian,
            "dutch" to DictationLanguage.Dutch, "нидерландский" to DictationLanguage.Dutch,
            "portuguese" to DictationLanguage.Portuguese, "португальский" to DictationLanguage.Portuguese,
            "polish" to DictationLanguage.Polish, "польский" to DictationLanguage.Polish,
            "russian" to DictationLanguage.Russian, "русский" to DictationLanguage.Russian,
            "kazakh" to DictationLanguage.Kazakh, "казахский" to DictationLanguage.Kazakh,
            "қазақ" to DictationLanguage.Kazakh, "қазақ тілі" to DictationLanguage.Kazakh, "казакша" to DictationLanguage.Kazakh,
        ).forEach { (name, language) -> put(name, language) }
    }

    /** The language named on [window]'s lower keys, or null when none of them names one Hex dictates. */
    fun read(window: AccessibilityWindowInfo): DictationLanguage? {
        val root = window.root ?: return null
        val keyboard = Rect().also { window.getBoundsInScreen(it) }
        if (keyboard.isEmpty) return null
        val lower = keyboard.top + keyboard.height() * 2 / 5
        val queue = ArrayDeque<AccessibilityNodeInfo>().apply { add(root) }
        val bounds = Rect()
        val seen = mutableListOf<String>()
        var visited = 0
        var found: DictationLanguage? = null
        while (queue.isNotEmpty() && visited < MAX_NODES && found == null) {
            val node = queue.removeFirst()
            visited++
            node.getBoundsInScreen(bounds)
            if (bounds.top >= lower) {
                for (label in listOfNotNull(node.text, node.contentDescription)) {
                    val text = label.toString()
                    if (seen.size < 40) seen += text
                    found = found ?: language(text)
                }
            }
            for (index in 0 until node.childCount) node.getChild(index)?.let(queue::add)
        }
        // Key labels only (the lower rows, never the suggestions): what a keyboard exposes, to tune [names] by.
        Log.i("HexKeyboardLabel", "${root.packageName}: ${found?.code ?: "none"} from ${visited} nodes; lower labels $seen")
        return found
    }

    /** "‹ English ›", "English (US)", "РУССКИЙ" → the language it names. */
    internal fun language(label: String): DictationLanguage? {
        val name = label.filterNot { it in "‹›<>«»◀▶◂▸" }.substringBefore(" (").trim().lowercase(Locale.ROOT)
        return if (name.isEmpty()) null else names[name]
    }
}
