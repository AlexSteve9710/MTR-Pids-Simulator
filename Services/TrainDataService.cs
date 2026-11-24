using MTR.PIDS.Models;

namespace MTR.PIDS.Services;

public sealed class TrainDataService : IDisposable
{
    private const int SimulationRowCount = 4;
    private const int SimulationHeadwayMinutes = 3;

    // Mostly the first terminus with an occasional second one, echoing the
    // reference screens (羅湖 / 落馬洲 / 羅湖 / 羅湖).
    private static readonly int[] SimulationDestinationPattern = [0, 1, 0, 0];

    private readonly MtrApiService _api = new();
    private readonly StationCatalogService _catalog;
    private readonly List<TrainInfo> _simulated = [];
    private int _simulationCursor;

    public TrainDataService(StationCatalogService catalog) => _catalog = catalog;

    public void ResetSimulation()
    {
        _simulated.Clear();
        _simulationCursor = 0;
    }

    public async Task<ScheduleResult> GetTrainsAsync(PidsConfig config, CancellationToken cancellationToken)
    {
        if (!config.IsSimulationMode)
        {
            // The Next Train API documents TC/EN; SC is translated locally.
            var apiLanguage = config.Language == "SC" ? "TC" : config.Language;
            return await _api.GetScheduleAsync(
                config.LineCode, config.StationCode, config.Direction, apiLanguage, cancellationToken);
        }

        return GetSimulation(config);
    }

    /// <summary>
    /// Simulation keeps absolute arrival times between refreshes so the
    /// countdown ticks down; trains are retired as they arrive and the board
    /// is topped up from the tail.
    /// </summary>
    private ScheduleResult GetSimulation(PidsConfig config)
    {
        var now = DateTime.Now;
        _simulated.RemoveAll(t => t.ArrivalTime <= now);

        var destinations = GetSimulationDestinations(config.LineCode);
        var nextArrival = _simulated.Count > 0 ? _simulated.Max(t => t.ArrivalTime) : now;

        while (_simulated.Count < SimulationRowCount)
        {
            nextArrival = nextArrival.AddMinutes(SimulationHeadwayMinutes);
            var patternIndex = SimulationDestinationPattern[_simulationCursor++ % SimulationDestinationPattern.Length];
            var destination = destinations.Count == 0
                ? ""
                : destinations[Math.Min(patternIndex, destinations.Count - 1)];

            _simulated.Add(new TrainInfo
            {
                DestinationCode = destination,
                Platform = "1",
                Language = config.Language,
                ArrivalTime = nextArrival,
                Minutes = Math.Max(0, (int)Math.Ceiling((nextArrival - now).TotalMinutes))
            });
        }

        for (var i = 0; i < _simulated.Count; i++)
            _simulated[i].Sequence = (i + 1).ToString();

        return new ScheduleResult(_simulated.ToList(), false);
    }

    private List<string> GetSimulationDestinations(string lineCode)
    {
        var line = _catalog.FindLine(lineCode);
        var destinations = new List<string>();
        if (line is { Stations.Count: > 0 })
        {
            destinations.Add(line.Stations[0].Code);
            if (line.Stations.Count > 1) destinations.Add(line.Stations[^1].Code);
        }
        return destinations;
    }

    public void Dispose() => _api.Dispose();
}
