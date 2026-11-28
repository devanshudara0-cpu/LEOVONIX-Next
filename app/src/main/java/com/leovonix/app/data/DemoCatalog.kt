package com.leovonix.app.data

private const val BBB = "https://archive.org/download/BigBuckBunny_124/Content/big_buck_bunny_720p_surround.mp4"
private const val SINTEL_TRAILER = "https://download.blender.org/durian/trailer/sintel_trailer-480p.mp4"
private const val ELEPHANTS = "https://archive.org/download/ElephantsDream/ed_1024_512kb.mp4"
private const val TEARS = "https://archive.org/download/Tears-of-Steel/tears_of_steel_720p.mp4"
private const val MUX_HLS = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"
private const val APPLE_HLS = "https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8"
private const val POSTER = "https://image.tmdb.org/t/p/w500"
private const val BACKDROP = "https://image.tmdb.org/t/p/w1280"

val demoCatalog: List<Media> = listOf(
    Media(
        id = "neon-horizon",
        title = "Neon Horizon",
        year = 2026,
        rating = 8.7,
        durationMinutes = 128,
        genres = listOf("Sci-Fi", "Thriller"),
        synopsis = "A courier discovers a city hidden inside the signal of a dying satellite. To expose the truth, she must outrun the corporation that built her memories.",
        posterUrl = "$POSTER/1pdfLvkbY9ohJlCjQH2CZjjYVvJ.jpg",
        backdropUrl = "$BACKDROP/xOMo8BRK7PfcJv9JCnx7s5hj0PX.jpg",
        videoUrl = BBB,
        isNew = true
    ),
    Media(
        id = "midnight-protocol",
        title = "Midnight Protocol",
        year = 2025,
        rating = 8.3,
        durationMinutes = 116,
        genres = listOf("Action", "Crime"),
        synopsis = "An off-grid fixer takes one last job: recover a stolen ledger before sunrise. Every ally has a price, and every exit is watched.",
        posterUrl = "$POSTER/8Gxv8gSFCU0XGDykEGv7zR1n2ua.jpg",
        backdropUrl = "$BACKDROP/fm6KqXpk3M2HVveHwCrBSSBaO0V.jpg",
        videoUrl = SINTEL_TRAILER,
        isNew = true
    ),
    Media(
        id = "solar-drift",
        title = "Solar Drift",
        year = 2026,
        rating = 8.1,
        durationMinutes = 104,
        genres = listOf("Adventure", "Sci-Fi"),
        synopsis = "A salvage crew wakes from cryo-sleep a thousand years off course. Their only route home runs through a star that should not exist.",
        posterUrl = "$POSTER/gEU2QniE6E77NI6lCU6MxlNBvIx.jpg",
        backdropUrl = "$BACKDROP/xJHokMbljvjADYdit5fK5VQsXEG.jpg",
        videoUrl = ELEPHANTS,
        isNew = true
    ),
    Media(
        id = "the-last-signal",
        title = "The Last Signal",
        year = 2024,
        rating = 7.9,
        durationMinutes = 98,
        genres = listOf("Mystery", "Drama"),
        synopsis = "A radio astronomer hears a voice she buried years ago. The broadcast is coming from a station that closed before she was born.",
        posterUrl = "$POSTER/74xTEgt7R36Fpooo50r9T25onhq.jpg",
        backdropUrl = "$BACKDROP/b0PlSFdDwbyK0cf5RxwDpaOJQvQ.jpg",
        videoUrl = MUX_HLS
    ),
    Media(
        id = "velvet-storm",
        title = "Velvet Storm",
        year = 2025,
        rating = 7.6,
        durationMinutes = 111,
        genres = listOf("Romance", "Drama"),
        synopsis = "Two rival storm chasers share one truck and one impossible forecast. The tornado is the easy part.",
        posterUrl = "$POSTER/oYuLEt3zVCKq57qu2F8dT7NIa6f.jpg",
        backdropUrl = "$BACKDROP/s3TBrRGB1iav7gFOCNx3H31MoES.jpg",
        videoUrl = APPLE_HLS
    ),
    Media(
        id = "iron-tide",
        title = "Iron Tide",
        year = 2026,
        rating = 8.0,
        durationMinutes = 122,
        genres = listOf("Action", "War"),
        synopsis = "A decommissioned carrier becomes the last line of defense when a rogue fleet seizes the shipping lanes.",
        posterUrl = "$POSTER/vZloFAK7NmvMGKE7VkF5UHaz0I.jpg",
        backdropUrl = "$BACKDROP/h8gHn0OzBoaefsYseUByqsmEDMY.jpg",
        videoUrl = BBB,
        isNew = true
    ),
    Media(
        id = "paper-moons",
        title = "Paper Moons",
        year = 2023,
        rating = 8.4,
        durationMinutes = 106,
        genres = listOf("Drama"),
        synopsis = "A family-run cinema refuses to close. Its final projectionist begins screening the lives the audience never lived.",
        posterUrl = "$POSTER/8Vt6mWEReuy4Of61Lnj5Xj704m8.jpg",
        backdropUrl = "$BACKDROP/4HodYYKEIsGOdinkGi2Ucz6X9i0.jpg",
        videoUrl = SINTEL_TRAILER
    ),
    Media(
        id = "zero-hour",
        title = "Zero Hour",
        year = 2025,
        rating = 7.8,
        durationMinutes = 95,
        genres = listOf("Thriller"),
        synopsis = "A bomb disposal expert has sixty minutes to clear a building she designed. The timer is not the only thing lying.",
        posterUrl = "$POSTER/62HCnUTziyWcpDaBO2i1DX17ljH.jpg",
        backdropUrl = "https://picsum.photos/seed/zerohour/1600/900",
        videoUrl = ELEPHANTS
    ),
    Media(
        id = "echo-chamber",
        title = "Echo Chamber",
        year = 2024,
        rating = 7.5,
        durationMinutes = 101,
        genres = listOf("Horror", "Mystery"),
        synopsis = "A podcast host records an empty house. Every episode returns with one more voice in the room.",
        posterUrl = "$POSTER/t6HIqrRAclMCA60NsSmeqe9RmNV.jpg",
        backdropUrl = "https://picsum.photos/seed/echochamber/1600/900",
        videoUrl = MUX_HLS
    ),
    Media(
        id = "gold-coast",
        title = "Gold Coast",
        year = 2026,
        rating = 7.7,
        durationMinutes = 109,
        genres = listOf("Comedy", "Crime"),
        synopsis = "Three retirees rob a beachside casino with a stolen bus and absolutely no plan. The bus is the plan.",
        posterUrl = "$POSTER/qJ2tW6WMUDux911r6m7haRef0WH.jpg",
        backdropUrl = "https://picsum.photos/seed/goldcoast/1600/900",
        videoUrl = APPLE_HLS,
        isNew = true
    ),
    Media(
        id = "deep-blue",
        title = "Deep Blue",
        year = 2023,
        rating = 8.2,
        durationMinutes = 114,
        genres = listOf("Documentary", "Nature"),
        synopsis = "A year beneath the surface of the Indian Ocean, where light ends and a hidden civilization of creatures begins.",
        posterUrl = "$POSTER/7IiTTgloJzvGI1TAYymCfbfl3vT.jpg",
        backdropUrl = "https://picsum.photos/seed/deepblue/1600/900",
        videoUrl = BBB
    ),
    Media(
        id = "afterglow",
        title = "Afterglow",
        year = 2025,
        rating = 8.5,
        durationMinutes = 118,
        genres = listOf("Sci-Fi", "Romance"),
        synopsis = "Two strangers meet in the last hour of a simulated world. When the simulation resets, only one of them remembers.",
        posterUrl = "$POSTER/u68AjlvlutfEIcpmbYpKcdi09ut.jpg",
        backdropUrl = "https://picsum.photos/seed/afterglow/1600/900",
        videoUrl = SINTEL_TRAILER
    ),
    Media(
        id = "big-buck-bunny",
        title = "Big Buck Bunny",
        year = 2008,
        rating = 8.1,
        durationMinutes = 10,
        genres = listOf("Animation", "Comedy"),
        synopsis = "A gentle giant rabbit takes revenge on three bullying rodents in the Blender Foundation's open-movie classic.",
        posterUrl = "https://picsum.photos/seed/bigbuckbunny/600/900",
        backdropUrl = "https://picsum.photos/seed/bigbuckbunny/1600/900",
        videoUrl = BBB,
        source = "Open Movies"
    ),
    Media(
        id = "sintel",
        title = "Sintel",
        year = 2010,
        rating = 8.2,
        durationMinutes = 15,
        genres = listOf("Animation", "Fantasy"),
        synopsis = "A young woman crosses a hostile world to reunite with the dragon she raised. A landmark open-movie short.",
        posterUrl = "https://picsum.photos/seed/sintel/600/900",
        backdropUrl = "https://picsum.photos/seed/sintel/1600/900",
        videoUrl = SINTEL_TRAILER,
        source = "Open Movies"
    ),
    Media(
        id = "tears-of-steel",
        title = "Tears of Steel",
        year = 2012,
        rating = 7.4,
        durationMinutes = 12,
        genres = listOf("Sci-Fi", "Action"),
        synopsis = "A team of scientists tries to undo a robot uprising by recreating a lost moment in Amsterdam.",
        posterUrl = "https://picsum.photos/seed/tearsofsteel/600/900",
        backdropUrl = "https://picsum.photos/seed/tearsofsteel/1600/900",
        videoUrl = TEARS,
        source = "Open Movies"
    ),
    Media(
        id = "mux-adaptive",
        title = "Mux Adaptive Stream",
        year = 2026,
        rating = 8.0,
        durationMinutes = 0,
        genres = listOf("Test", "HLS"),
        synopsis = "Adaptive-bitrate HLS test stream from Mux. Switch quality from the player menu to exercise ABR playback.",
        posterUrl = "https://picsum.photos/seed/muxhls/600/900",
        backdropUrl = "https://picsum.photos/seed/muxhls/1600/900",
        videoUrl = MUX_HLS,
        source = "HLS Test Lab",
        isLive = true
    ),
    Media(
        id = "apple-bipbop",
        title = "Apple BipBop HLS",
        year = 2026,
        rating = 7.9,
        durationMinutes = 0,
        genres = listOf("Test", "HLS"),
        synopsis = "Apple's fMP4 BipBop stream for testing HLS, alternate audio, and subtitle track selection.",
        posterUrl = "https://picsum.photos/seed/applehls/600/900",
        backdropUrl = "https://picsum.photos/seed/applehls/1600/900",
        videoUrl = APPLE_HLS,
        source = "HLS Test Lab",
        isLive = true
    )
)

fun mediaById(id: String): Media? = demoCatalog.firstOrNull { it.id == id } ?: MediaRegistry.find(id)

val featuredMedia: List<Media> = demoCatalog.filter { it.source == "LEOVONIX Originals" }.take(3)

val continueWatching: List<Media> = demoCatalog.filter { it.source == "LEOVONIX Originals" }.drop(3).take(5)

val trendingMedia: List<Media> = demoCatalog.sortedByDescending { it.rating }.take(10)

val newMedia: List<Media> = demoCatalog.filter { it.isNew }.take(8)
