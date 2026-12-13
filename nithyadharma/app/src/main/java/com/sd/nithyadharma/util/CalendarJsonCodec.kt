package com.sd.nithyadharma.util

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonDeserializer
import com.google.gson.JsonPrimitive
import com.google.gson.JsonSerializer
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

object CalendarJsonCodec {

    private val gson: Gson = GsonBuilder()
        .registerTypeAdapter(
            LocalDate::class.java,
            JsonSerializer<LocalDate> { src, _, _ ->
                if (src == null) null else JsonPrimitive(src.toString())
            }
        )
        .registerTypeAdapter(
            LocalDate::class.java,
            JsonDeserializer { json, _, _ ->
                if (json == null) null
                else LocalDate.parse(json.asString)
            }
        )
        .registerTypeAdapter(
            LocalDateTime::class.java,
            JsonSerializer<LocalDateTime> { src, _, _ ->
                if (src == null) null else JsonPrimitive(src.toString())
            }
        )
        .registerTypeAdapter(
            LocalDateTime::class.java,
            JsonDeserializer { json, _, _ ->
                if (json == null) null
                else LocalDateTime.parse(json.asString)
            }
        )
        .registerTypeAdapter(
            LocalTime::class.java,
            JsonSerializer<LocalTime> { src, _, _ ->
                if (src == null) null else JsonPrimitive(src.toString())
            }
        )
        .registerTypeAdapter(
            LocalTime::class.java,
            JsonDeserializer { json, _, _ ->
                if (json == null) null
                else LocalTime.parse(json.asString)
            }
        )
        .create()

    fun <T> encode(value: T): String =
        gson.toJson(value)

    fun <T> decode(json: String, type: Class<T>): T =
        gson.fromJson(json, type)
}