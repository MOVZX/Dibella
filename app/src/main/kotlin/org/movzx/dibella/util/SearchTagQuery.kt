package org.movzx.dibella.util

/**
 * Maps a search phrase to Civitai tag ids.
 *
 * The v1 images endpoint has no text query parameter, so a video search is expressed as a tag
 * filter, and a list of tag ids is combined with AND. Words the user typed are all kept; a
 * synonym contributes only its closest tag, because adding a broader tag to the AND removes more
 * results than it adds.
 */
object SearchTagQuery {
    /** Returns a comma separated tag id list, or null when the phrase names no known tag. */
    fun tagIdsFor(
        query: String,
        names: List<String>,
        ids: List<Int>,
    ): String? {
        val byName = names.mapIndexed { index, name -> name.lowercase().trim() to ids[index] }.toMap()

        val matched = LinkedHashSet<Int>()

        for (token in tokenize(query)) {
            byName[token]?.let { matched.add(it) }
        }

        if (matched.isEmpty()) {
            for (token in tokenize(query)) {
                val closest = SYNONYMS[token]?.firstNotNullOfOrNull { byName[it] }

                if (closest != null) {
                    matched.add(closest)

                    break
                }
            }
        }

        return if (matched.isEmpty()) null else matched.joinToString(",")
    }

    private fun tokenize(query: String): List<String> =
        query.lowercase().split(Regex("[^a-z0-9 ]+")).flatMap { it.split(" ") }.filter { it.length > 2 }

    private val SYNONYMS =
        mapOf(
            "blowjob" to listOf("fellatio", "oral"),
            "bj" to listOf("fellatio", "oral"),
            "headjob" to listOf("fellatio", "oral"),
            "titjob" to listOf("sexual acts"),
            "handjob" to listOf("sexual acts"),
            "sex" to listOf("sexual acts"),
            "nude" to listOf("nudity", "partial nudity", "explicit female nudity"),
            "topless" to listOf("partial nudity"),
            "boobs" to listOf("breats", "huge breasts"),
            "tits" to listOf("breats", "huge breasts"),
            "ass" to listOf("sexual acts"),
            "cum" to listOf("cum", "cum in mouth", "facial"),
            "facial" to listOf("facial", "cum"),
            "lingerie" to listOf("lingerie", "sexy attire"),
            "bikini" to listOf("sexy attire"),
            "car" to listOf("car", "sports car", "transportation"),
            "woman" to listOf("woman"),
            "women" to listOf("woman"),
            "girl" to listOf("woman", "anime"),
            "man" to listOf("man"),
            "men" to listOf("man"),
            "cat" to listOf("cat", "animal"),
            "dog" to listOf("dog", "animal"),
            "dragon" to listOf("dragon", "fantasy"),
            "robot" to listOf("robot", "sci-fi"),
            "city" to listOf("city", "architecture", "outdoors"),
            "landscape" to listOf("landscape", "outdoors"),
            "food" to listOf("food"),
            "space" to listOf("astronomy"),
            "armor" to listOf("armor", "costume"),
            "photo" to listOf("photography", "photorealistic"),
            "realistic" to listOf("photorealistic", "photography"),
            "anime" to listOf("anime"),
            "game" to listOf("game character"),
            "gaming" to listOf("game character"),
            "apocalypse" to listOf("post apocalyptic"),
            "latex" to listOf("latex clothing", "sexy attire"),
            "clothes" to listOf("clothing", "costume"),
            "costume" to listOf("costume", "clothing"),
        )
}
