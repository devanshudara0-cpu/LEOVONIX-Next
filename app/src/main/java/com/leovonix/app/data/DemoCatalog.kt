package com.leovonix.app.data

val demoCatalog: List<Media> = listOf(
    Media(
        id = "stree-2-2024",
        title = "Stree 2: Sarkate Ka Aatank",
        year = 2024,
        rating = 8.4,
        durationMinutes = 147,
        genres = listOf("Comedy", "Horror"),
        synopsis = "The town of Chanderi is being haunted again, this time by a headless entity named Sarkate who is abducting progressive women. Vicky and his friends must team up with Stree to save the town.",
        posterUrl = "https://upload.wikimedia.org/wikipedia/en/a/a1/Stree_2.jpg",
        backdropUrl = "https://upload.wikimedia.org/wikipedia/en/a/a1/Stree_2.jpg",
        videoUrl = "",
        source = "HindMoviez",
        providerId = "hindmoviez",
        providerItemId = "https://v5.hindmovie.im/stree-2-2024-hindi-480p-720p-1080p/",
        isNew = true
    ),
    Media(
        id = "pushpa-2-the-rule",
        title = "Pushpa 2: The Rule",
        year = 2024,
        rating = 8.6,
        durationMinutes = 195,
        genres = listOf("Action", "Crime", "Thriller"),
        synopsis = "The clash between Pushpa Raj and Bhanwar Singh Shekhawat continues as Pushpa consolidates his syndicate rule across the red sanders trade network.",
        posterUrl = "https://upload.wikimedia.org/wikipedia/en/1/11/Pushpa_2-_The_Rule.jpg",
        backdropUrl = "https://upload.wikimedia.org/wikipedia/en/1/11/Pushpa_2-_The_Rule.jpg",
        videoUrl = "",
        source = "HindMoviez",
        providerId = "hindmoviez",
        providerItemId = "https://v5.hindmovie.im/pushpa-2-the-rule-2024-dual-audio-hindi-telugu-480p-720p-1080p/",
        isNew = true
    ),
    Media(
        id = "kalki-2898-ad",
        title = "Kalki 2898 AD",
        year = 2024,
        rating = 8.1,
        durationMinutes = 181,
        genres = listOf("Sci-Fi", "Action", "Mythology"),
        synopsis = "In the dystopian city of Kasi, 2898 AD, a modern avatar of Vishnu is destined to protect humanity from Supreme Yaskin's oppressive regime.",
        posterUrl = "https://upload.wikimedia.org/wikipedia/en/4/4c/Kalki_2898_AD.jpg",
        backdropUrl = "https://upload.wikimedia.org/wikipedia/en/4/4c/Kalki_2898_AD.jpg",
        videoUrl = "",
        source = "HindMoviez",
        providerId = "hindmoviez",
        providerItemId = "https://v5.hindmovie.im/kalki-2898-ad-2024-hindi-480p-720p-1080p/",
        isNew = true
    ),
    Media(
        id = "deadpool-and-wolverine",
        title = "Deadpool & Wolverine",
        year = 2024,
        rating = 8.0,
        durationMinutes = 128,
        genres = listOf("Action", "Comedy", "Sci-Fi"),
        synopsis = "Wolverine is recovering from his injuries when he crosses paths with the loudmouth Deadpool. They team up to defeat a common enemy threatening their timeline.",
        posterUrl = "https://images.metahub.space/poster/medium/tt6263850/img",
        backdropUrl = "https://images.metahub.space/background/medium/tt6263850/img",
        videoUrl = "",
        source = "HDHub4u",
        providerId = "hdhub4u",
        isNew = true
    ),
    Media(
        id = "solo-leveling",
        title = "Solo Leveling: ReAwakening",
        year = 2024,
        rating = 8.5,
        durationMinutes = 115,
        genres = listOf("Anime", "Action", "Fantasy"),
        synopsis = "Sung Jin-woo, the weakest E-rank hunter, is chosen by the mysterious System and gains the unique ability to level up infinitely.",
        posterUrl = "https://images.metahub.space/poster/medium/tt33428606/img",
        backdropUrl = "https://images.metahub.space/background/medium/tt33428606/img",
        videoUrl = "",
        source = "Anime Universe",
        providerId = "anime-kitsu",
        isNew = true
    ),
    Media(
        id = "demon-slayer-infinity-castle",
        title = "Demon Slayer: Kimetsu No Yaiba",
        year = 2024,
        rating = 8.7,
        durationMinutes = 120,
        genres = listOf("Anime", "Action", "Supernatural"),
        synopsis = "Tanjiro Kamado and the Hashira prepare for the ultimate confrontation inside the Infinity Castle to eliminate Muzan Kibutsuji.",
        posterUrl = "https://images.metahub.space/poster/medium/tt32820897/img",
        backdropUrl = "https://images.metahub.space/background/medium/tt32820897/img",
        videoUrl = "",
        source = "Anime Universe",
        providerId = "anime-kitsu",
        isNew = true
    ),
    Media(
        id = "dune-part-two",
        title = "Dune: Part Two",
        year = 2024,
        rating = 8.5,
        durationMinutes = 166,
        genres = listOf("Sci-Fi", "Adventure"),
        synopsis = "Paul Atreides unites with Chani and the Fremen while seeking revenge against the conspirators who destroyed his family.",
        posterUrl = "https://image.tmdb.org/t/p/w500/1pdfLvkbY9ohJlCjQH2CZjjYVvJ.jpg",
        backdropUrl = "https://image.tmdb.org/t/p/w1280/xOMo8BRK7PfcJv9JCnx7s5hj0PX.jpg",
        videoUrl = "",
        source = "HDHub4u",
        providerId = "hdhub4u"
    ),
    Media(
        id = "jawan-2023",
        title = "Jawan",
        year = 2023,
        rating = 7.9,
        durationMinutes = 169,
        genres = listOf("Action", "Thriller"),
        synopsis = "A high-octane action thriller outlining the emotional journey of a man set out to rectify the wrongs in the society, with help from a band of fearless women.",
        posterUrl = "https://image.tmdb.org/t/p/w500/8Gxv8gSFCU0XGDykEGv7zR1n2ua.jpg",
        backdropUrl = "https://image.tmdb.org/t/p/w1280/fm6KqXpk3M2HVveHwCrBSSBaO0V.jpg",
        videoUrl = "",
        source = "HindMoviez",
        providerId = "hindmoviez"
    )
)

fun mediaById(id: String): Media? = demoCatalog.firstOrNull { it.id == id } ?: MediaRegistry.find(id)

val featuredMedia: List<Media> = demoCatalog.take(3)

val continueWatching: List<Media> = demoCatalog.drop(3).take(4)

val trendingMedia: List<Media> = demoCatalog.sortedByDescending { it.rating }

val newMedia: List<Media> = demoCatalog.filter { it.isNew }
