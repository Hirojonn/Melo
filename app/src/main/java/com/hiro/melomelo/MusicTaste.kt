package com.hiro.melomelo

import android.content.Context
import org.json.JSONObject

/**
 * Learned music taste (Spotify-style): counts the genres and artists the
 * listener actually plays so queues and Autoplay can keep playing what the
 * listener likes (e.g. a Pop-heavy history keeps generating Pop).
 *
 * Genres are inferred from the track title/artist with keyword hints and
 * known artist seeds, so it works for local files and online sources alike
 * without any extra metadata or network call.
 */
internal data class TasteSnapshot(
    val genrePlays: Map<String, Int> = emptyMap(),
    val artistPlays: Map<String, Int> = emptyMap(),
) {
    /** Most-played genre, or null when nothing has been classified yet. */
    val dominantGenre: String?
        get() = genrePlays
            .filterKeys { it != MusicTaste.UNKNOWN_GENRE }
            .maxByOrNull { it.value }
            ?.takeIf { it.value > 0 }
            ?.key

    /**
     * Score bonus for a candidate track: big boost for the listener's top
     * genre, smaller boost for secondary genres weighted by play share, and a
     * familiarity boost for artists the listener already plays.
     */
    fun candidateBoost(title: String, artist: String): Int {
        var boost = 0
        val genre = MusicTaste.genreOf(title, artist)
        val top = dominantGenre
        if (genre != null && genre != MusicTaste.UNKNOWN_GENRE) {
            if (genre == top) {
                boost += 18
            } else {
                val plays = genrePlays[genre] ?: 0
                val topPlays = top?.let { genrePlays[it] } ?: 0
                if (plays > 0 && topPlays > 0) boost += (plays * 12) / topPlays
            }
        }
        val artistKey = MusicTaste.artistKey(artist)
        if (artistKey.isNotEmpty()) {
            val plays = artistPlays[artistKey] ?: 0
            if (plays > 0) boost += minOf(12, 3 + plays * 2)
        }
        return boost
    }
}

internal object MusicTaste {
    const val UNKNOWN_GENRE = "Other"
    private const val PREFS = "melo_taste"
    private const val KEY_GENRES = "genre_plays"
    private const val KEY_ARTISTS = "artist_plays"
    private const val MAX_ARTISTS = 250
    private const val MAX_GENRES = 24

    // Known artist seeds per genre. Order matters: more specific genres are
    // checked before the broad Pop list.
    private val artistSeeds: List<Pair<String, List<String>>> = listOf(
        "OPM" to listOf(
            "cup of joe", "sb19", "bini", "ben&ben", "ben and ben", "zack tabudlo",
            "adie", "arthur nery", "lola amour", "iv of spades", "moira dela torre",
            "juan karlos", "dilaw", "sun krim", "mayonnaise", "eraserheads",
            "parokya ni edgar", "kamikazee", "urbandub", "sponge cola", "silent sanctuary",
            "this band", "magnus haven", "rob daniel", "healy after dark", "any name's okay",
            "caleb santos", "kai honest", "deny", "over october", "never the strangers",
            "sunkissed lola", "maki", "bgyo", "al james", "tj monterde", "jireh lim",
        ),
        "K-Pop" to listOf(
            "bts", "blackpink", "twice", "newjeans", "stray kids", "aespa", "ive",
            "enhypen", "seventeen", "itzy", "le sserafim", "red velvet", "mamamoo",
            "g idle", "g i dle", "txt", "tomorrow x together", "nct", "exo", "girls generation",
            "jimin", "jung kook", "v ", "lisa", "rose", "jennie", "jisoo", "taeyeon",
            "iu", "taeyang", "gdragon", "bigbang", "shinee", "got7", "monsta x",
            "ateez", "zb1", "zerobaseone", "riize", "boynextdoor", "tws", "illit", "babymonster",
        ),
        "Hip-Hop" to listOf(
            "kendrick lamar", "drake", "travis scott", "kanye", "jay-z", "jay z", "eminem",
            "21 savage", "future", "j cole", "j. cole", "nicki minaj", "cardi b", "lil ",
            "metro boomin", "playboi carti", "tyler the creator", "asap rocky", "a\$ap rocky",
            "tyga", "wiz khalifa", "snoop dogg", "dr dre", "50 cent", "migos", "offset",
            "quavo", "takeoff", "gunna", "lil baby", "da baby", "dababy", "polo g", "roddy ricch",
            "doja cat", "megan thee stallion", "ice spice", "central cee", "jack harlow",
            "post malone", "juice wrld", "xxxtentacion", "lil uzi vert", "cordae", "jpegmafia",
        ),
        "R&B" to listOf(
            "sza", "frank ocean", "daniel caesar", "h.e.r.", "her ", "usher", "chris brown",
            "brent faiyaz", "summer walker", "jhené aiko", "jhene aiko", "kehlani", "giveon",
            "snoh aalegra", "alicia keys", "beyonce", "beyoncé", "rihanna", "ne-yo", "neyo",
            "trey songz", "miguel", "the weeknd", "partynextdoor", "6lack", "6lack",
            "kali uchis", "destinys child", "destiny's child", "toni braxton", "mary j blige",
            "steve lacy", "omar apollo", "pink sweat\$", "bruno major",
        ),
        "Metal" to listOf(
            "metallica", "slipknot", "iron maiden", "black sabbath", "bring me the horizon",
            "system of a down", "korn", "disturbed", "avenged sevenfold", "pantera",
            "megadeth", "trivium", "parkway drive", "killswitch engage", "opeth", "gojira",
            "dream theater", "tool", "deftones", "spiritbox", "sleep token",
        ),
        "EDM" to listOf(
            "alan walker", "avicii", "marshmello", "tiesto", "tïesto", "martin garrix",
            "zedd", "kygo", "calvin harris", "david guetta", "skrillex", "illenium",
            "chainsmokers", "the chainsmokers", "daft punk", "deadmau5", "zedd", "afrojack",
            "hardwell", "steve aoki", "diplo", "major lazer", "flume", "odesza", "porter robinson",
            "madeon", "alesso", "galantis", "louis the child", "gryffin", "slander", "nicky romero",
            "armin van buuren", "above & beyond", "pegboard nerds", "ncs", "faded",
        ),
        "Rock" to listOf(
            "nirvana", "queen", "linkin park", "green day", "foo fighters", "ac/dc", "acdc",
            "guns n", "guns n' roses", "radiohead", "arctic monkeys", "imagine dragons",
            "paramore", "my chemical romance", "evanescence", "bon jovi", "aerosmith",
            "led zeppelin", "pink floyd", "the beatles", "oasis", "coldplay", "muse",
            "fall out boy", "panic at the disco", "twenty one pilots", "three days grace",
            "nickelback", "creed", "audioslave", "soundgarden", "pearl jam", "red hot chili peppers",
            "the rolling stones", "the who", "journey", "eagles", "the smiths", "the cure",
            "the 1975", "wake me up", "maneskin", "måneskin",
        ),
        "Country" to listOf(
            "johnny cash", "dolly parton", "luke combs", "morgan wallen", "chris stapleton",
            "kacey musgraves", "willie nelson", "garth brooks", "carrie underwood",
            "blake shelton", "zac brown band", "florida georgia line", "thomas rhett",
            "sam hunt", "dan + shay", "lady a", "tim mcgraw", "faith hill", "shania twain",
            "keith urban", "brad paisley", "miranda lambert", "jason aldean", "kane brown",
        ),
        "Jazz" to listOf(
            "frank sinatra", "miles davis", "john coltrane", "ella fitzgerald", "louis armstrong",
            "bill evans", "chet baker", "nina simone", "duke ellington", "dave brubeck",
            "stan getz", "charles mingus", "thelonious monk", "art blakey", "oscar peterson",
            "billie holiday", "sarah vaughan", "nat king cole", "tony bennett", "norah jones",
            "diana krall", "michael buble", "michael bublé", "laufey", "snoh",
        ),
        "Classical" to listOf(
            "beethoven", "mozart", "bach", "chopin", "debussy", "tchaikovsky", "vivaldi",
            "liszt", "rachmaninoff", "handel", "brahms", "schubert", "schumann", "haydn",
            "mahler", "paganini", "satie", "ravel", "verdi", "puccini", "wagner",
            "ludovico einaudi", "yiruma", "two steps from hell", "hans zimmer",
        ),
        "Pop" to listOf(
            "bruno mars", "taylor swift", "adele", "billie eilish", "ed sheeran",
            "ariana grande", "dua lipa", "olivia rodrigo", "justin bieber", "shawn mendes",
            "harry styles", "selena gomez", "katy perry", "maroon 5", "charlie puth",
            "camila cabello", "halsey", "lady gaga", "miley cyrus", "demi lovato",
            "sam smith", "sia", "pink", "kesha", "ava max", "bebe rexha", "anne-marie",
            "anne marie", "lauv", "troye sivan", "conan gray", "gracie abrams", "sabrina carpenter",
            "chappell roan", "addison rae", "carly rae jepsen", "one direction", "little mix",
            "fifth harmony", "why don't we", "bts pop", "jung kook", "jimin", "v",
        ),
    )

    // Explicit genre words in the title or artist text.
    private val keywordMap: List<Pair<String, String>> = listOf(
        "k pop" to "K-Pop",
        "kpop" to "K-Pop",
        "opm" to "OPM",
        "pinoy" to "OPM",
        "hip hop" to "Hip-Hop",
        "rap" to "Hip-Hop",
        "rnb" to "R&B",
        "r b" to "R&B",
        "edm" to "EDM",
        "techno" to "EDM",
        "house" to "EDM",
        "dubstep" to "EDM",
        "metal" to "Metal",
        "metalcore" to "Metal",
        "punk" to "Rock",
        "rock" to "Rock",
        "jazz" to "Jazz",
        "classical" to "Classical",
        "piano" to "Classical",
        "country" to "Country",
        "reggae" to "Reggae",
        "lofi" to "Lo-Fi",
        "lo fi" to "Lo-Fi",
        "acoustic" to "Acoustic",
        "ballad" to "Ballad",
        "pop" to "Pop",
    )

    private fun normalize(text: String): String =
        text.lowercase()
            .replace(Regex("""[\[\(\{][^\]\)\}]*[\]\)\}]"""), " ")
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

    internal fun artistKey(artist: String): String = normalize(artist)

    /** Infers a genre from the track title/artist, or null when unknown. */
    fun genreOf(title: String, artist: String): String? {
        val artistText = normalize(artist)
        val titleText = normalize(title)
        val combined = "$artistText $titleText"
        for ((keyword, genre) in keywordMap) {
            val pattern = Regex("(?<![a-z])" + Regex.escape(keyword) + "(?![a-z])")
            if (pattern.containsMatchIn(combined)) return genre
        }
        for ((genre, seeds) in artistSeeds) {
            if (seeds.any { seed ->
                    artistText.contains(seed) || titleText.contains(seed)
                }
            ) {
                return genre
            }
        }
        return null
    }

    @Synchronized
    fun snapshot(context: Context): TasteSnapshot {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return TasteSnapshot(
            genrePlays = readCounts(prefs.getString(KEY_GENRES, null)),
            artistPlays = readCounts(prefs.getString(KEY_ARTISTS, null)),
        )
    }

    /** Records one play of (title, artist) into the persistent taste profile. */
    @Synchronized
    fun record(context: Context, title: String, artist: String) {
        if (title.isBlank() && artist.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val genres = readCounts(prefs.getString(KEY_GENRES, null)).toMutableMap()
        val artists = readCounts(prefs.getString(KEY_ARTISTS, null)).toMutableMap()
        val genre = genreOf(title, artist)
        if (genre != null) {
            genres[genre] = (genres[genre] ?: 0) + 1
        } else {
            genres[UNKNOWN_GENRE] = (genres[UNKNOWN_GENRE] ?: 0) + 1
        }
        val key = artistKey(artist)
        if (key.isNotEmpty()) {
            artists[key] = (artists[key] ?: 0) + 1
        }
        val trimmedGenres = genres.entries.sortedByDescending { it.value }.take(MAX_GENRES)
            .associate { it.key to it.value }
        val trimmedArtists = artists.entries.sortedByDescending { it.value }.take(MAX_ARTISTS)
            .associate { it.key to it.value }
        prefs.edit()
            .putString(KEY_GENRES, writeCounts(trimmedGenres))
            .putString(KEY_ARTISTS, writeCounts(trimmedArtists))
            .apply()
    }

    private fun readCounts(raw: String?): Map<String, Int> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val keys = obj.keys()
            val result = mutableMapOf<String, Int>()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = obj.optInt(key, 0)
                if (key.isNotBlank() && value > 0) result[key] = value
            }
            result
        }.getOrDefault(emptyMap())
    }

    private fun writeCounts(map: Map<String, Int>): String {
        val obj = JSONObject()
        map.forEach { (key, value) -> obj.put(key, value) }
        return obj.toString()
    }
}
