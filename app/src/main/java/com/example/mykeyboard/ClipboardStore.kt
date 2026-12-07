package com.example.mykeyboard

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

// তালিকার একটা লেখা
class ClipItem(
    val id: Long,
    val text: String,
    val pinned: Boolean,
    val folderId: Long      // ০ হলে কোনো ফোল্ডারে নেই
)

// একটা ফোল্ডার
class ClipFolder(val id: Long, val name: String)

// লেখা কোথায় রাখা হবে
sealed class ClipPlace {
    object Recent : ClipPlace()
    object Pinned : ClipPlace()
    class Folder(val id: Long) : ClipPlace()
}

// কপি করা লেখা, পিন আর ফোল্ডারের হিসাব (ফোনে জমা থাকে)
class ClipboardStore(context: Context) {

    private class Entry(
        val id: Long,
        val text: String,
        var pinned: Boolean,
        var folderId: Long
    )

    private class Fold(val id: Long, var name: String)

    private val prefs = context.getSharedPreferences("clip_history", Context.MODE_PRIVATE)

    private val entries = ArrayList<Entry>()   // নতুনটা আগে
    private val folders = ArrayList<Fold>()    // ওপর থেকে নিচের ক্রমে
    private var nextId = 1L
    private var nextFolderNo = 1

    // =====================================================
    //  সীমা (এখানের সংখ্যা বদলে ঠিক করুন)
    // =====================================================
    private val maxRecent = 50            // Recent-এ সর্বোচ্চ কয়টা লেখা থাকবে
    private val maxLength = 300_000       // একটা লেখা সর্বোচ্চ কত অক্ষরের হবে (বড় কোডও জমবে)
    private val maxRecentChars = 1_000_000 // Recent-এর সব লেখা মিলিয়ে সর্বোচ্চ কত অক্ষর
    // =====================================================

    init {
        load()
    }

    // ---------- তালিকা দেখা ----------

    fun items(place: ClipPlace): List<ClipItem> {
        val list = when (place) {
            is ClipPlace.Recent -> entries.filter { !it.pinned && it.folderId == 0L }
            is ClipPlace.Pinned -> entries.filter { it.pinned }
            is ClipPlace.Folder -> entries.filter { it.folderId == place.id }
        }
        return list.map { ClipItem(it.id, it.text, it.pinned, it.folderId) }
    }

    fun folders(): List<ClipFolder> = folders.map { ClipFolder(it.id, it.name) }

    // ---------- লেখা যোগ, মোছা, সরানো ----------

    // নতুন কপি যোগ করে (আগে থেকে থাকলে নিজের জায়গায় ওপরে তোলে)
    fun add(text: String) {
        val t = text.trim()
        if (t.isEmpty() || t.length > maxLength) return
        val existing = entries.firstOrNull { it.text == t }
        if (existing != null) {
            entries.remove(existing)
            entries.add(0, existing)
        } else {
            entries.add(0, Entry(nextId++, t, false, 0L))
        }
        trimRecent()
        save()
    }

    fun remove(id: Long) {
        entries.removeAll { it.id == id }
        save()
    }

    // লেখাটা Recent, Pinned বা কোনো ফোল্ডারে সরায়
    fun moveTo(id: Long, place: ClipPlace) {
        val e = entries.firstOrNull { it.id == id } ?: return
        when (place) {
            is ClipPlace.Recent -> {
                e.pinned = false
                e.folderId = 0L
            }
            is ClipPlace.Pinned -> {
                e.pinned = true
                e.folderId = 0L
            }
            is ClipPlace.Folder -> {
                if (folders.none { it.id == place.id }) return
                e.pinned = false
                e.folderId = place.id
            }
        }
        entries.remove(e)
        entries.add(0, e)
        if (place is ClipPlace.Recent) trimRecent()
        save()
    }

    // ---------- ফোল্ডার ----------

    // "Folder 1", "Folder 2" নামে নতুন ফোল্ডার বানায়
    fun createFolder(): ClipFolder {
        val f = Fold(nextId++, "Folder ${nextFolderNo++}")
        folders.add(f)
        save()
        return ClipFolder(f.id, f.name)
    }

    // ফোল্ডার ওপরে (-১) বা নিচে (+১) সরায়
    fun moveFolder(id: Long, delta: Int): Boolean {
        val i = folders.indexOfFirst { it.id == id }
        val j = i + delta
        if (i < 0 || j < 0 || j >= folders.size) return false
        val f = folders.removeAt(i)
        folders.add(j, f)
        save()
        return true
    }

    // ফোল্ডার মোছে, ভেতরের লেখাগুলো Recent-এ ফিরে যায় (মোছা হয় না)
    fun deleteFolder(id: Long) {
        entries.filter { it.folderId == id }.forEach { it.folderId = 0L }
        folders.removeAll { it.id == id }
        save()
    }

    // ---------- ভেতরের কাজ ----------

    // Recent সীমার বেশি হলে (সংখ্যায় বা মোট অক্ষরে) সবচেয়ে পুরনোগুলো বাদ দেয়
    private fun trimRecent() {
        fun recentCount() = entries.count { !it.pinned && it.folderId == 0L }
        fun recentChars() = entries
            .filter { !it.pinned && it.folderId == 0L }
            .sumOf { it.text.length }

        while (recentCount() > 1 &&
            (recentCount() > maxRecent || recentChars() > maxRecentChars)
        ) {
            val idx = entries.indexOfLast { !it.pinned && it.folderId == 0L }
            if (idx < 0) break
            entries.removeAt(idx)
        }
    }

    private fun load() {
        try {
            val raw = prefs.getString("data3", null)
            if (raw != null) {
                val root = JSONObject(raw)
                nextId = root.optLong("nextId", 1L)
                nextFolderNo = root.optInt("nextFolderNo", 1)

                val fa = root.optJSONArray("folders") ?: JSONArray()
                for (i in 0 until fa.length()) {
                    val o = fa.getJSONObject(i)
                    folders.add(Fold(o.getLong("id"), o.getString("name")))
                }
                val ia = root.optJSONArray("items") ?: JSONArray()
                for (i in 0 until ia.length()) {
                    val o = ia.getJSONObject(i)
                    entries.add(
                        Entry(
                            o.getLong("id"),
                            o.getString("t"),
                            o.optBoolean("p", false),
                            o.optLong("f", 0L)
                        )
                    )
                }
                return
            }

            // আগের সংস্করণের তালিকা থাকলে সেটা নিয়ে আসে (পিনসহ)
            val oldRaw = prefs.getString("items2", null)
            if (oldRaw != null) {
                val arr = JSONArray(oldRaw)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    entries.add(Entry(nextId++, o.getString("t"), o.optBoolean("p", false), 0L))
                }
            } else {
                val arr = JSONArray(prefs.getString("items", "[]"))
                for (i in 0 until arr.length()) {
                    entries.add(Entry(nextId++, arr.getString(i), false, 0L))
                }
            }
        } catch (_: Exception) {
            entries.clear()
            folders.clear()
        }
    }

    private fun save() {
        val root = JSONObject()
        root.put("nextId", nextId)
        root.put("nextFolderNo", nextFolderNo)

        val fa = JSONArray()
        folders.forEach { fa.put(JSONObject().put("id", it.id).put("name", it.name)) }
        root.put("folders", fa)

        val ia = JSONArray()
        entries.forEach {
            ia.put(
                JSONObject()
                    .put("id", it.id)
                    .put("t", it.text)
                    .put("p", it.pinned)
                    .put("f", it.folderId)
            )
        }
        root.put("items", ia)

        prefs.edit().putString("data3", root.toString()).apply()
    }
}
