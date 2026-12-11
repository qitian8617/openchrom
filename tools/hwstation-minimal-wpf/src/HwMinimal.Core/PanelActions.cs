namespace HwMinimal;

/// <summary>
/// Faces for the single main-screen buttons in MainActivity
/// analysisActionRow, tempControlActionRow, mainFidActionRow.
/// A click does not by itself confirm hardware state.
/// </summary>
public readonly record struct ActionFace(string Text, bool Enabled, string Role)
{
    public bool Sends => Role is PanelActions.Start or PanelActions.Stop or PanelActions.ValveOpen or PanelActions.ValveClose or PanelActions.Ignite;
}

public static class PanelActions
{
    public const string Start = "start";
    public const string Stop = "stop";
    public const string None = "none";
    public const string ValveOpen = "valve-open";
    public const string ValveClose = "valve-close";
    public const string Ignite = "ignite";

    public static ActionFace Analysis(string? phase, bool deviceAcq = false)
    {
        if (deviceAcq || phase is "WaitAck" or "WaitPair" or "Running" or "Draining")
        {
            return new("停止", true, Stop);
        }
        return new("启动", true, Start);
    }

    public static string AnalysisStatus(string? phase, bool deviceAcq = false)
    {
        bool running = deviceAcq || phase is "WaitAck" or "WaitPair" or "Running" or "Draining";
        return running ? "采集状态: 采集中" : "采集状态: 待机";
    }

    public static ActionFace Heat(bool linked, bool? runningConfirmed, bool gasOk)
    {
        if (!linked || runningConfirmed == null)
        {
            return new("停止", true, Stop);
        }
        if (runningConfirmed == true)
        {
            return new("停止", true, Stop);
        }
        if (!gasOk)
        {
            return new("启动", true, None);
        }
        return new("启动", true, Start);
    }

    public static string HeatStatus(bool linked, bool? runningConfirmed)
    {
        if (!linked || runningConfirmed == null)
        {
            return "温控状态未知。停止仍可发送，断连不会记成已关闭。";
        }
        return runningConfirmed == true
            ? "温控已确认启动。停止要等停止应答，才算关闭。"
            : "温控未启动。";
    }

    public static bool? HeatAfterStart(bool? previous, bool gasOk, bool allWriteOk)
    {
        if (!gasOk)
        {
            return previous;
        }
        return allWriteOk ? true : previous;
    }

    public static bool? HeatAfterStop(bool allWriteOk)
    {
        return allWriteOk ? false : null;
    }

    public static ActionFace Valve(bool? openConfirmed)
    {
        return openConfirmed == true
            ? new("关闭空气阀", true, ValveClose)
            : new("打开空气阀", true, ValveOpen);
    }

    public static bool? ValveAfterReply(bool? previous, string reply, string sentRole)
    {
        if (reply == null || reply.IndexOf("WRITE_OK", StringComparison.Ordinal) < 0)
        {
            return previous;
        }
        if (sentRole == ValveOpen)
        {
            return true;
        }
        if (sentRole == ValveClose)
        {
            return false;
        }
        return previous;
    }

    public static bool? ValveAfterRead(bool? previous, string json, bool readReachedDevice)
    {
        if (!readReachedDevice)
        {
            return null;
        }
        bool saw = false;
        bool open = false;
        foreach (string key in new[] { "valve", "valve1", "valve2" })
        {
            if (JsonFields.TryBool(json, key, out bool flag))
            {
                saw = true;
                open |= flag;
            }
        }
        return saw ? open : previous;
    }

    public static ActionFace Ignition(bool inProgress)
    {
        return inProgress
            ? new("点火中...", false, None)
            : new("执行点火流程", true, Ignite);
    }

    public static bool IgnitionAccepted(string reply)
    {
        if (string.IsNullOrWhiteSpace(reply))
        {
            return false;
        }
        if (reply.Contains("未连接", StringComparison.Ordinal)
            || reply.Contains("未发送", StringComparison.Ordinal)
            || reply.Contains("WRITE_FAIL", StringComparison.Ordinal))
        {
            return false;
        }
        return true;
    }
}
