namespace FixNear.Web.ViewModels;

public sealed record ProgressStep(string Label, string Tone, string? Time, string? Note);

public static class ProgressTimeline
{
    private static readonly int[] RepairPath = [1, 2, 4, 5, 6, 7, 8, 9, 10];

    public static IReadOnlyList<ProgressStep> RepairOverview(int status, IEnumerable<int> observedStatuses)
    {
        var observed = observedStatuses.ToHashSet();
        var current = Array.IndexOf(RepairPath, status);
        var result = RepairPath.Select((step, index) => new ProgressStep(
            RecordLabels.Request(step),
            step == status ? (status == 10 ? "done" : "current") :
                observed.Contains(step) && (current < 0 || index < current) ? "done" : "future",
            null, null)).ToList();
        if (status is 3 or 11)
            result.Add(new ProgressStep(RecordLabels.Request(status), "stopped", null, null));
        return result;
    }

    // Chỉ tô xanh các mốc có dữ liệu lịch sử thật. Không giả lập thời gian.
    public static IReadOnlyList<ProgressStep> Repair(RequestDetail detail)
    {
        var history = detail.History.OrderBy(h => h.Created).ToList();
        var result = history.Select((h, i) => new ProgressStep(
            RecordLabels.Request(h.Status),
            h.Status is 3 or 11 ? "stopped" : i == history.Count - 1 && h.Status == detail.Status && detail.Status != 10 ? "current" : "done",
            h.Created.AddHours(7).ToString("dd/MM/yyyy HH:mm"),
            FixNear.Helpers.WebDisplay.HistoryText(h.Reason))).ToList();

        if (history.Count == 0 || history[^1].Status != detail.Status)
            result.Add(new ProgressStep(RecordLabels.Request(detail.Status), detail.Status is 3 or 11 ? "stopped" : detail.Status == 10 ? "done" : "current", null, "Trạng thái hiện tại"));

        var index = Array.IndexOf(RepairPath, detail.Status);
        if (index >= 0)
        {
            foreach (var next in RepairPath.Skip(index + 1))
                result.Add(new ProgressStep(RecordLabels.Request(next), "future", null, "Chưa thực hiện"));
        }
        return result;
    }
}
