package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkbenchDao {
    // Custom MCP Providers
    @Query("SELECT * FROM custom_mcps ORDER BY createdAt DESC")
    fun observeCustomMcps(): Flow<List<CustomMcpEntity>>

    @Query("SELECT * FROM custom_mcps WHERE isEnabled = 1 ORDER BY createdAt DESC")
    suspend fun getEnabledCustomMcps(): List<CustomMcpEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCustomMcp(mcp: CustomMcpEntity): Long

    @Update
    suspend fun updateCustomMcp(mcp: CustomMcpEntity)

    @Query("DELETE FROM custom_mcps WHERE id = :id")
    suspend fun deleteCustomMcp(id: Long)

    // Automation Workflows
    @Query("SELECT * FROM automation_workflows ORDER BY createdAt DESC")
    fun observeWorkflows(): Flow<List<AutomationWorkflowEntity>>

    @Query("SELECT COUNT(*) FROM automation_workflows")
    suspend fun countWorkflows(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkflow(workflow: AutomationWorkflowEntity): Long

    @Update
    suspend fun updateWorkflow(workflow: AutomationWorkflowEntity)

    @Query("DELETE FROM automation_workflows WHERE id = :id")
    suspend fun deleteWorkflow(id: Long)

    // Automation Logs
    @Query("SELECT * FROM automation_logs ORDER BY timestamp DESC LIMIT 80")
    fun observeRecentLogs(): Flow<List<AutomationLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: AutomationLogEntity)

    @Query("DELETE FROM automation_logs")
    suspend fun clearLogs()
}
