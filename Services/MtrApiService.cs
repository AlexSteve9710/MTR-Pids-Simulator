using System.Globalization;
using System.Net.Http;
using System.Text.Json;
using MTR.PIDS.Models;

namespace MTR.PIDS.Services;

public sealed class MtrApiException(string message) : Exception(message);

public sealed class MtrApiService : IDisposable
{
    private readonly HttpClient _http = new() { Timeout = TimeSpan.FromSeconds(8) };
    private const string Endpoint = "https://rt.data.gov.hk/v1/transport/mtr/getSchedule.php";

    public async Task<ScheduleResult> GetScheduleAsync(
        string line, string station, string direction, string language, CancellationToken cancellationToken = default)
    {
        var url = $"{Endpoint}?line={Uri.EscapeDataString(line)}&sta={Uri.EscapeDataString(station)}&lang={language}";
        using var response = await _http.GetAsync(url, cancellationToken);
        response.EnsureSuccessStatusCode();
        await using var stream = await response.Content.ReadAsStreamAsync(cancellationToken);
        using var doc = await JsonDocument.ParseAsync(stream, cancellationToken: cancellationToken);
        var root = doc.RootElement;

        if (root.ValueKind != JsonValueKind.Object)
            throw new MtrApiException("The MTR API returned an unexpected response.");

        var status = root.TryGetProperty("status", out var statusEl) && statusEl.ValueKind == JsonValueKind.Number
            ? statusEl.GetInt32()
            : 0;
        var message = ReadString(root, "message");
        if (status != 1)
            throw new MtrApiException(string.IsNullOrWhiteSpace(message) ? "The MTR API returned an alert." : message);

        var currentText = ReadString(root, "curr_time");
        if (string.IsNullOrWhiteSpace(currentText)) currentText = ReadString(root, "sys_time");

        // The API reports Hong Kong wall-clock times with no time zone attached.
        // Anchor that clock to the local one so arrivals convert correctly on
        // machines outside UTC+8 (and stay immune to clock skew between the two).
        var apiNow = ParseTime(currentText);
        var localNow = DateTime.Now;
        var clockOffset = apiNow is null ? TimeSpan.Zero : localNow - apiNow.Value;

        var isDelay = string.Equals(ReadString(root, "isdelay"), "Y", StringComparison.OrdinalIgnoreCase);
        var trains = new List<TrainInfo>();

        if (root.TryGetProperty("data", out var data) && data.ValueKind == JsonValueKind.Object)
        {
            var key = $"{line}-{station}";
            if (data.TryGetProperty(key, out var stationData) && stationData.ValueKind == JsonValueKind.Object)
            {
                if (stationData.TryGetProperty(direction, out var items) && items.ValueKind == JsonValueKind.Array)
                {
                    foreach (var item in items.EnumerateArray())
                    {
                        var arrival = ParseTime(ReadString(item, "time"));
                        if (arrival is null) continue;

                        var localArrival = arrival.Value + clockOffset;
                        var minutes = Math.Max(0, (int)Math.Ceiling((localArrival - localNow).TotalMinutes));
                        trains.Add(new TrainInfo
                        {
                            Sequence = ReadString(item, "seq"),
                            DestinationCode = ReadString(item, "dest"),
                            Language = language,
                            Platform = ReadString(item, "plat"),
                            ArrivalTime = localArrival,
                            Minutes = minutes
                        });
                    }
                }
            }
        }

        return new ScheduleResult(trains.OrderBy(t => t.ArrivalTime).Take(4).ToList(), isDelay);
    }

    private static string ReadString(JsonElement element, string property)
    {
        if (!element.TryGetProperty(property, out var value)) return "";
        return value.ValueKind == JsonValueKind.String ? value.GetString() ?? "" : value.ToString();
    }

    private static DateTime? ParseTime(string value)
    {
        if (string.IsNullOrWhiteSpace(value) || value == "-") return null;
        return DateTime.TryParseExact(value, "yyyy-MM-dd HH:mm:ss", CultureInfo.InvariantCulture,
            DateTimeStyles.None, out var parsed) ? parsed : null;
    }

    public void Dispose() => _http.Dispose();
}
