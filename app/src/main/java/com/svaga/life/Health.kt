package com.svaga.life

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

/** Steps and sleep from Health Connect. Only daily totals are read; nothing leaves the phone. */
class Health(private val ctx: Context) {
    val permissions = setOf(
        HealthPermission.getReadPermission(StepsRecord::class),
        HealthPermission.getReadPermission(SleepSessionRecord::class),
    )

    val available: Boolean get() = HealthConnectClient.getSdkStatus(ctx) == HealthConnectClient.SDK_AVAILABLE

    /** Health Connect is on the phone but needs an update (or to be installed from the store). */
    val needsInstall: Boolean get() = HealthConnectClient.getSdkStatus(ctx) == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED

    private val client by lazy { HealthConnectClient.getOrCreate(ctx) }

    suspend fun granted(): Boolean = available && client.permissionController.getGrantedPermissions().containsAll(permissions)

    suspend fun stepsOn(day: LocalDate): Long {
        val z = ZoneId.systemDefault()
        val r = client.aggregate(
            AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), TimeRangeFilter.between(day.atStartOfDay(z).toInstant(), day.plusDays(1).atStartOfDay(z).toInstant())),
        )
        return r[StepsRecord.COUNT_TOTAL] ?: 0L
    }

    /** Minutes slept in the night that ends on [day] (sessions that end between 18:00 the evening before and 18:00 on the day). */
    suspend fun sleepMinutesFor(day: LocalDate): Long {
        val z = ZoneId.systemDefault()
        val from = day.minusDays(1).atTime(18, 0).atZone(z).toInstant()
        val to = day.atTime(18, 0).atZone(z).toInstant()
        val res = client.readRecords(ReadRecordsRequest(SleepSessionRecord::class, TimeRangeFilter.between(from, to)))
        return res.records.sumOf { Duration.between(it.startTime, it.endTime).toMinutes() }
    }
}
