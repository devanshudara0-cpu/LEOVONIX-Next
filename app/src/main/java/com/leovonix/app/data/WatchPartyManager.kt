package com.leovonix.app.data

import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

object WatchPartyManager {
    private val apps = ConcurrentHashMap<String, FirebaseApp>()
    private val rr = AtomicInteger(0)

    data class Room(val code: String, val serverIndex: Int, val isHost: Boolean)

    @Volatile var currentRoom: Room? = null
        private set

    private fun db(config: FirebaseConfig): DatabaseReference {
        val app = apps.computeIfAbsent(config.projectId) { pid ->
            val options = FirebaseOptions.Builder()
                .setApiKey(config.apiKey)
                .setDatabaseUrl(config.databaseUrl)
                .setProjectId(config.projectId)
                .setApplicationId("com.leovonix.app")
                .build()
            FirebaseApp.initializeApp(com.leovonix.api.getContext() as android.content.Context, options, "leo-$pid")
                ?: FirebaseApp.getInstance("leo-$pid")
        }
        return FirebaseDatabase.getInstance(app).reference
    }

    private fun serverFor(index: Int): FirebaseConfig = watchPartyServers[index % watchPartyServers.size]

    fun createRoom(): Room {
        val idx = rr.getAndIncrement() % watchPartyServers.size
        val code = "wp" + (100000 + (System.currentTimeMillis() % 900000))
        val room = Room(code, idx, isHost = true)
        currentRoom = room
        val ref = db(serverFor(idx)).child("rooms").child(code)
        ref.child("host").setValue("LEOVONIX")
        ref.child("state").setValue(mapOf("isPlaying" to true, "position" to 0L, "ts" to System.currentTimeMillis()))
        return room
    }

    fun joinRoom(code: String): Room? {
        // Try each server until the room exists.
        for (i in watchPartyServers.indices) {
            val ref = db(serverFor(i)).child("rooms").child(code)
            val snap = ref.child("host").get()
            if (snap.result.exists()) {
                val room = Room(code, i, isHost = false)
                currentRoom = room
                return room
            }
        }
        return null
    }

    fun leave() {
        currentRoom = null
    }

    fun publishState(isPlaying: Boolean, positionMs: Long) {
        val room = currentRoom ?: return
        val ref = db(serverFor(room.serverIndex)).child("rooms").child(room.code).child("state")
        ref.setValue(mapOf("isPlaying" to isPlaying, "position" to positionMs, "ts" to System.currentTimeMillis()))
    }

    fun sendChat(text: String) {
        val room = currentRoom ?: return
        val ref = db(serverFor(room.serverIndex)).child("rooms").child(room.code).child("chat")
        ref.push().setValue(mapOf("sender" to "LEOVONIX", "text" to text, "ts" to System.currentTimeMillis()))
    }

    fun chatRef(): DatabaseReference? {
        val room = currentRoom ?: return null
        return db(serverFor(room.serverIndex)).child("rooms").child(room.code).child("chat")
    }

    fun stateRef(): DatabaseReference? {
        val room = currentRoom ?: return null
        return db(serverFor(room.serverIndex)).child("rooms").child(room.code).child("state")
    }
}