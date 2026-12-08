package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "custom_mcps")
data class CustomMcpEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val endpointUrl: String,
    val transportType: String = "Streamable HTTP",
    val description: String = "",
    val isEnabled: Boolean = true,
    val lastToolCount: Int = 0,
    val lastStatus: String = "Not tested",
    val discoveredToolsJson: String = "[]",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "automation_workflows")
data class AutomationWorkflowEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val platform: String,
    val promptCommand: String,
    val providerId: String,
    val lastRunStatus: String = "Ready",
    val lastRunSummary: String = "",
    val lastRunAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "automation_logs")
data class AutomationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val source: String,
    val action: String,
    val detail: String,
    val success: Boolean = true
)
