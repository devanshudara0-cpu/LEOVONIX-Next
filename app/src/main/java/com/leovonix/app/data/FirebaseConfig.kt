package com.leovonix.app.data

data class FirebaseConfig(
    val apiKey: String,
    val databaseUrl: String,
    val projectId: String
)

// 6 free Spark-plan projects (round-robin; add more later).
val watchPartyServers: List<FirebaseConfig> = listOf(
    FirebaseConfig("AIzaSyBWbP2J2vwQV-9S51VPWaidibsTdzy3N4I", "https://leovonix-wp1-default-rtdb.firebaseio.com", "leovonix-wp1"),
    FirebaseConfig("AIzaSyDycQiPR8hA23QZwOFON8dDjxiS5d4w81k", "https://leovonix-wp2-default-rtdb.firebaseio.com", "leovonix-wp2"),
    FirebaseConfig("AIzaSyA9lYzNBA6Ujv2QodDRBh-MFfmI-xD1-mE", "https://leovonix-wp3-default-rtdb.firebaseio.com", "leovonix-wp3"),
    FirebaseConfig("AIzaSyDkyAQTsN4RbBejRIVuPWt0MJyTC9UYoyQ", "https://leovonix-wp4-default-rtdb.firebaseio.com", "leovonix-wp4"),
    FirebaseConfig("AIzaSyA6zvnhwoaxylmcJMz-xfCePJuGrwVQXCw", "https://leovonix-wp5-default-rtdb.firebaseio.com", "leovonix-wp5"),
    FirebaseConfig("AIzaSyD7-rTHGX7Y9wnH44P84IhaHRxxQ0qoR8k", "https://leovonix-wp6-default-rtdb.firebaseio.com", "leovonix-wp6"),
)