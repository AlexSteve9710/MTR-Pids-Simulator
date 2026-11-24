package hk.mtr.pids.data

/**
 * Real or simulated departures. Simulation keeps absolute arrival times between
 * refreshes, so the countdown ticks down and the board is topped up from the tail,
 * exactly like the desktop build.
 */
class TrainRepository(
    private val catalog: StationCatalog,
    private val api: MtrApiClient = MtrApiClient(),
) {
    private val simulated = mutableListOf<TrainInfo>()
    private var cursor = 0

    fun resetSimulation() {
        simulated.clear()
        cursor = 0
    }

    suspend fun trains(config: PidsConfig, now: Long): ScheduleResult {
        if (!config.simulation) {
            // The API documents TC/EN; Simplified is translated locally.
            val apiLanguage = if (config.language == "SC") "TC" else config.language
            return api.schedule(config.lineCode, config.stationCode, config.direction, apiLanguage)
        }
        return simulate(config, now)
    }

    private fun simulate(config: PidsConfig, now: Long): ScheduleResult {
        simulated.removeAll { it.arrivalAt <= now }

        val destinations = destinations(config.lineCode)
        var nextArrival = simulated.maxOfOrNull { it.arrivalAt } ?: now

        while (simulated.size < ROW_COUNT) {
            nextArrival += HEADWAY_MINUTES * 60_000L
            val patternIndex = DESTINATION_PATTERN[cursor++ % DESTINATION_PATTERN.size]
            val destination = destinations.getOrNull(patternIndex) ?: destinations.firstOrNull() ?: ""

            simulated += TrainInfo(
                sequence = (simulated.size + 1).toString(),
                destinationCode = destination,
                platform = "1",
                arrivalAt = nextArrival,
            )
        }

        for (index in simulated.indices) {
            simulated[index] = simulated[index].copy(sequence = (index + 1).toString())
        }

        return ScheduleResult(simulated.toList(), isDelay = false)
    }

    private fun destinations(lineCode: String): List<String> {
        val line = catalog.line(lineCode) ?: return emptyList()
        if (line.stations.isEmpty()) return emptyList()

        val first = line.stations.first().code
        val last = line.stations.lastOrNull()?.code
        return if (last != null && last != first) listOf(first, last) else listOf(first)
    }

    private companion object {
        const val ROW_COUNT = 4
        const val HEADWAY_MINUTES = 3

        /** Mostly the first terminus with an occasional second one. */
        val DESTINATION_PATTERN = intArrayOf(0, 1, 0, 0)
    }
}
