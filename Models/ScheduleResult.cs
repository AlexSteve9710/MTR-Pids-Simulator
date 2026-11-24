namespace MTR.PIDS.Models;

public sealed record ScheduleResult(IReadOnlyList<TrainInfo> Trains, bool IsDelay);
