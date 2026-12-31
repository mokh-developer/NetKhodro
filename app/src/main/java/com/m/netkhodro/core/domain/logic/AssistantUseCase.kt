package com.m.netkhodro.core.domain.logic

import com.m.netkhodro.core.datastore.UserPreferences
import com.m.netkhodro.feature.reports.data.VehicleAnalysis
import com.m.netkhodro.feature.reports.data.VehicleSnapshot
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Connects the rule engine to real vehicle data and remembers which
 * insights were already shown to avoid repeating messages.
 */
@Singleton
class AssistantUseCase @Inject constructor(
    private val preferences: UserPreferences
) {
    private val engine = AssistantRuleEngine()

    fun evaluate(
        snapshot: VehicleSnapshot,
        analysis: VehicleAnalysis,
        suppressedIds: Set<String>,
        now: Long = System.currentTimeMillis()
    ): List<AssistantInsight> {
        val ctx = AssistantContext(
            vehicle = snapshot.vehicle,
            serviceDues = analysis.serviceDues,
            records = snapshot.records,
            expenses = snapshot.expenses,
            odometerRecords = snapshot.odometerRecords,
            inspections = snapshot.inspections,
            costSummary = analysis.costSummary,
            now = now
        )
        return engine.evaluate(ctx, suppressedIds)
    }

    suspend fun suppressedIds(): Set<String> = preferences.shownAssistantIds.first()

    suspend fun markShown(insightId: String) = preferences.markAssistantShown(insightId)
}
