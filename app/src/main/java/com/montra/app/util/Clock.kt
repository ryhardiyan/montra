package com.montra.app.util

import java.time.LocalDate
import java.time.ZoneId

interface Clock {
    fun nowMillis(): Long
    fun zone(): ZoneId
    fun today(): LocalDate
    fun newId(): String
}

class SystemClock : Clock {
    override fun nowMillis(): Long = System.currentTimeMillis()
    override fun zone(): ZoneId = ZoneId.systemDefault()
    override fun today(): LocalDate = LocalDate.now(zone())
    override fun newId(): String = java.util.UUID.randomUUID().toString()
}
