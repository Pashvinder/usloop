package com.usloop.app.notifications

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.random.Random

object ReminderTemplates {
    val templates: List<String> = listOf(
        "{user}, it's {time} — it's time to record ❤️",
        "{user} ji, record the clips ✨",
        "{user}, add some clips to today's story 🎬",
        "It's {time}, {user}! Capture a quick 3-second moment 🌷",
        "{user}, your future self wants to see what {time} looked like 🎞️",
        "Knock knock {user} 👋 it's {time}, time for a tiny clip!",
        "{user} ji, camera misses you — shoot a quick clip 💛",
        "Clock says {time}, {user}! Freeze this vibe before it passes ✨",
        "Hey {user}, drop a quick clip for today's USLOOP reel 🧸",
        "{user}, 3 seconds is all it takes — record your {time} clip 🌿",
        "Aesthetic check at {time}, {user}! Hit record 📹",
        "{user} ji, don't let {time} slip away unrecorded 💫",
        "Little moments make the best vlogs, {user} — record at {time} 🌸",
        "{user}, your daily vlog is waiting for a {time} update 🎬",
        "Psst {user}! It's {time} — show what you're up to right now 👀",
        "{user} ji, ek chhota sa clip ho jaye? It's {time} ☀️",
        "Time check: {time}! {user}, tap and capture this moment 🫧",
        "{user}, keep the streak alive — add a {time} clip 🔥",
        "Just 3 seconds, {user}! Record what {time} looks like around you 🌼",
        "Hey {user} ❤️ your {time} reminder to film a quick memory!",
        "{user} ji, camera kholo aur ek pyaara sa clip banao ({time}) 🎞️",
        "Don't leave a gap at {time}, {user} — add a clip! 🧩",
        "{user}, turn {time} into a memory for tonight's vlog 🌙",
        "Quick vibe check at {time}, {user}! Record a 5s clip 🎧",
        "{user}, your vlog needs a {time} chapter 📖✨",
        "Hello {user}! It's {time} — capture the light, the mood, the moment 🌤️",
        "{user} ji, bas 3 second lagenge — record a clip for {time} 💫",
        "POV: It's {time} and {user} is filming a core memory 🎥",
        "{user}, small clips = big memories. Add your {time} clip! 🍓",
        "Ding dong! {time} alert for {user} — time to record 🔔",
        "{user}, what's happening at {time}? Save a snippet! 🪡",
        "Hey {user} ji, your daily reel is incomplete without {time} 🎞️",
        "{user}, take a breath and film a quick {time} clip 🍃",
        "It's {time} sharp, {user}! Capture this scene before it changes 🎬",
        "{user}, make today's vlog extra special — record at {time} 💖",
        "Gentle nudge at {time}, {user}: time to record a tiny clip 🕊️",
        "{user} ji, aaj ka vlog mast banega — add a {time} clip! 🌟",
        "Freeze frame! It's {time}, {user} — hit that shutter button 📸",
        "{user}, even a boring {time} looks cute in a daily vlog 🧸",
        "Hey {user}, 1 hour passed! Add a fresh {time} clip ⏳",
        "{user}, your friends will love seeing this {time} moment 💌",
        "It's {time}, {user}! Boomerang or 3s clip — your pick 🔄",
        "{user} ji, ek aur clip add karo — it's {time} already! ⏰",
        "{user}, capture the soundtrack of your {time} 🎶",
        "Reminder for {user}: it's {time}, record a tiny piece of today 🧩",
        "{user}, don't skip {time} — future you is watching 🍿",
        "Sweet {time} check-in, {user}! Film what's in front of you 🌷",
        "{user} ji, time flies! Grab a quick {time} clip now 🦋",
        "Hey {user}, let's add {time} to today's timeline 📍",
        "{user}, one tap to remember {time} forever ✨",
        "It's {time} o'clock, {user} — camera ready? Record! 🎬",
        "{user} ji, dil se ek clip record karo — it's {time} ❤️",
        "{user}, wrap up {time} with a quick 3-second clip 🎀"
    )

    fun pickMessage(
        username: String,
        recentIndices: List<Int>,
        nowMs: Long = System.currentTimeMillis()
    ): Pair<Int, String> {
        val candidates = templates.indices.filter { it !in recentIndices.takeLast(5) }
        val idx = candidates.randomOrNull(Random) ?: Random.nextInt(templates.size)
        val timeStr = SimpleDateFormat("h a", Locale.getDefault()).format(Date(nowMs))
        val safeUser = username.ifBlank { "friend" }
        val text = templates[idx]
            .replace("{user}", safeUser)
            .replace("{time}", timeStr)
        return idx to text
    }
}
