package com.example.test

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object MedicationStore {
    private const val PREFS = "med_reminder_prefs"
    private const val KEY = "medications"
    private val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun today(): String = dateFormat.format(Date())

    fun load(ctx: Context): MutableList<Medication> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, "[]") ?: "[]"
        val list = mutableListOf<Medication>()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val lastTaken = o.optString("lastTakenDate", "")
                list.add(
                    Medication(
                        id = o.getString("id"),
                        name = o.getString("name"),
                        dose = o.optString("dose", ""),
                        time = o.optString("time", "08:00"),
                        remindersEnabled = o.optBoolean("remindersEnabled", true),
                        lastTakenDate = if (lastTaken.isEmpty()) null else lastTaken
                    )
                )
            }
        } catch (_: Exception) {
            // Corrupt data: start fresh
        }
        return list
    }

    fun save(ctx: Context, meds: List<Medication>) {
        val arr = JSONArray()
        for (m in meds) {
            val o = JSONObject()
            o.put("id", m.id)
            o.put("name", m.name)
            o.put("dose", m.dose)
            o.put("time", m.time)
            o.put("remindersEnabled", m.remindersEnabled)
            o.put("lastTakenDate", m.lastTakenDate ?: "")
            arr.put(o)
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, arr.toString())
            .apply()
    }
}
