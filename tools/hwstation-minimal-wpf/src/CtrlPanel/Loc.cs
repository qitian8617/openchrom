using System.Windows;
using System.Windows.Controls;

namespace HwMinimal.CtrlPanel;

/// <summary>
/// Runtime Chinese/English copy. Static labels carry Loc.Zh and Loc.En.
/// </summary>
public static class Loc
{
    public static bool Chinese { get; set; } = true;

    public static readonly DependencyProperty ZhProperty = DependencyProperty.RegisterAttached(
        "Zh", typeof(string), typeof(Loc), new PropertyMetadata(null));

    public static readonly DependencyProperty EnProperty = DependencyProperty.RegisterAttached(
        "En", typeof(string), typeof(Loc), new PropertyMetadata(null));

    public static void SetZh(DependencyObject element, string value) => element.SetValue(ZhProperty, value);

    public static string? GetZh(DependencyObject element) => (string?)element.GetValue(ZhProperty);

    public static void SetEn(DependencyObject element, string value) => element.SetValue(EnProperty, value);

    public static string? GetEn(DependencyObject element) => (string?)element.GetValue(EnProperty);

    public static string S(string zh, string en) => Chinese ? zh : en;

    public static string EnOf(string zh) => Runtime.TryGetValue(zh, out string? en) ? en : zh;

    private static readonly Dictionary<string, string> Runtime = new()
    {
        ["就绪"] = "Ready",
        ["已经在连接或已连上。未再次连接。"] = "Already connecting or connected.",
        ["端口不正确"] = "Port is not valid",
        ["正在连接"] = "Connecting",
        ["已断开"] = "Disconnected",
        ["请先在参数页确认新鲜度"] = "Confirm freshness on the Params tab first",
        ["未找到频率文件"] = "Frequency file not found",
        ["频率不是 100 ms"] = "Frequency is not 100 ms",
        ["未找到 HWSendData.dll"] = "HWSendData.dll not found",
        ["频率 100 ms · HWSendData.dll 已就绪"] = "100 ms · HWSendData.dll ready",
        ["正在连接，尚未开始分析。"] = "Connecting. Analysis has not started.",
        ["已按保存的地址请求开始分析。先等设备确认和第一个真实点，再通知 HW 取数。"] = "Start requested. Waiting for the device and one real point before HW take.",
        ["已保存"] = "Saved",
        ["未连接，未停止分析。这不是停热。"] = "Not connected. Analysis was not stopped. Heat is unchanged.",
        ["已请求停止分析。这不是停止温控。"] = "Stop analysis requested. Heat is unchanged.",
        ["设备屏请求开始采集。"] = "The device screen asked to start acquisition.",
        ["设备屏请求停止采集。"] = "The device screen asked to stop acquisition.",
        ["已请求停止设备采集。这不是停热。"] = "Device acquisition stop requested. Heat is unchanged.",
        ["未读到升温程序"] = "Oven program was not read",
        ["已读取"] = "Read",
        ["升温程序是空的"] = "Oven program is empty",
        ["升温程序是空的，未发送。"] = "Oven program is empty. Not sent.",
        ["温度不是数字"] = "Temperature is not a number",
        ["保持不是数字"] = "Hold is not a number",
        ["已写入"] = "Written",
        ["未写入"] = "Not written",
        ["自动点火已打开"] = "Auto ignition on",
        ["未打开"] = "Not turned on",
        ["自动点火已关闭"] = "Auto ignition off",
        ["未关闭"] = "Not turned off",
        ["进样设定是空的，未发送。"] = "Inlet setpoint is empty. Not sent.",
        ["进样设定已写入"] = "Inlet setpoint written",
        ["进样设定没有写入"] = "Inlet setpoint was not written",
        ["检测器设定是空的，未发送。"] = "Detector setpoint is empty. Not sent.",
        ["检测器设定已写入"] = "Detector setpoint written",
        ["检测器设定没有写入"] = "Detector setpoint was not written",
        ["已请求加热"] = "Heat start requested",
        ["已请求停止加热"] = "Heat stop requested",
        ["仪器没有接受这一步"] = "The instrument did not accept that step",
        ["已请求开始分析。设备确认后通知 HW 绘图，再转发真实点。"] = "Analysis start requested. After the device confirms, HW is told to plot and real points are forwarded.",
        ["氢气和空气都要在 0.1 MPa 以上且不超过 3 秒，才启动加热。停止不受这一条限制。"] = "Heat start needs H2 and air at or above 0.1 MPa within 3 seconds. Stop is not limited.",
        ["两路气压未在 3 秒内都 ≥ 0.1 MPa，未发送加热启动。"] = "H2 and air were not both at or above 0.1 MPa within 3 seconds. Heat start was not sent.",
        ["未连接。已发送的停止不会把温控记成关闭。"] = "Not connected. A sent stop is not recorded as heat off.",
        ["加热设定是空的，未发送。"] = "Setpoints are empty. Not sent.",
        ["未连接，空气阀状态未知，未改记为开或关。"] = "Not connected. Air valve stays unknown.",
        ["点火进行中。协议没有单独的停止点火命令，关阀不会当作停止点火。"] = "Ignition is in progress. There is no stop-ignition command.",
        ["点火命令没有被接受，可以再试。没有发送停止点火。"] = "Ignition was not accepted. No stop-ignition was sent.",
        ["点火已发出。没有停止点火命令。火焰以随后的状态读取为准，这不是已经着火。"] = "Ignition was sent. Flame state comes from the next read.",
        ["工程师授权已锁定。"] = "Engineer access is locked.",
        ["未连接。"] = "Not connected.",
        ["未读到"] = "Not read",
        ["已下载"] = "Downloaded",
        ["未下载"] = "Not downloaded",
        ["P、I、D 需要三个数"] = "P, I, and D each need a number",
        ["每路最多 8 组"] = "At most 8 groups on each output",
        ["请先选择一组"] = "Select a group first",
        ["时间点已删除"] = "Time point deleted",
        ["立即触发只记在本机，未下发仪器"] = "Trigger Now is stored on this panel and was not sent",
        ["循环设置已保存"] = "Loop settings saved",
        ["开启和关闭时间不能为空"] = "On and off times are required",
        ["时间点已保存"] = "Time point saved",
        ["启动"] = "Start",
        ["停止"] = "Stop",
        ["进行中"] = "Busy",
        ["空气阀状态未知"] = "Air valve unknown",
        ["打开空气阀"] = "Open Air Valve",
        ["关闭空气阀"] = "Close Air Valve",
        ["执行点火流程"] = "Execute Ignition",
        ["点火中..."] = "Igniting...",
        ["点火已发出"] = "Ignition sent",
        ["点火没有被接受"] = "Ignition was not accepted",
        ["已请求打开空气阀"] = "Open air valve requested",
        ["打开空气阀没有被接受"] = "Open air valve was not accepted",
        ["已请求关闭空气阀"] = "Close air valve requested",
        ["关闭空气阀没有被接受"] = "Close air valve was not accepted",
        ["采集状态: 待机"] = "Acquisition: Idle",
        ["采集状态: 采集中"] = "Acquisition: Running",
        ["进行中：已请求设备采集，尚未通知 HW。"] = "Busy: device start requested. HW has not been told to take.",
        ["进行中：等待真实点。HW 记录未确认。"] = "Busy: waiting for a real point. HW recording is not confirmed.",
        ["已向 HW 提交取数。这不是记录已确认。"] = "Take submitted to HW. Recording is not confirmed.",
        ["正在停止分析。这不是停热。"] = "Stopping analysis. Heat is unchanged.",
        ["这次分析无效，可以重新启动。"] = "This run is invalid. It can be started again.",
        ["离线"] = "Offline",
        ["本机"] = "Local",
        ["未联机"] = "Offline",
        ["本机可控"] = "This panel can control",
        ["写锁不在本面板"] = "Write lock is not this panel",
        ["已连接"] = "Connected",
        ["未连接"] = "Not connected",
        ["未知"] = "Unknown",
        ["运转"] = "Running",
        ["开"] = "Open",
        ["关"] = "Closed",
        ["状态未知"] = "Unknown",
        ["状态: 停止恒温"] = "Stopped",
        ["恒温状态"] = "Stable",
        ["升温状态"] = "Heating",
        ["降温状态"] = "Cooling",
        ["故障"] = "Fault",
        ["口令至少 8 位。未保存，没有默认口令。"] = "Password must be at least 8 characters. Nothing was saved.",
        ["已建立本进程口令。尚未解锁，未写入设备，也不读取 OpenChrom 的口令文件。"] = "Password created. Not unlocked yet. Nothing was written.",
        ["尚未建立口令，未解锁。"] = "No password yet. Not unlocked.",
        ["口令不对，未解锁。"] = "Wrong password. Not unlocked.",
        ["已解锁。只允许本进程随后的 PID 写入。"] = "Unlocked. PID writes from this process are allowed.",
        ["密码不正确"] = "Incorrect PIN",
        ["尚未保存配置"] = "Not saved yet",
        ["已保存"] = "Saved",
        ["配置已保存"] = "Settings saved",
        ["采样时间不能为空"] = "Sampling time cannot be empty",
        ["采样时间须大于或等于 0"] = "Sampling time must be at least 0",
        ["请为每个通道选择一个选项"] = "Select an option for every channel",
        ["正在扫描设备..."] = "Scanning for devices...",
        ["未发现设备，请检查网络或端口"] = "No devices found. Check network or port.",
    };

    public static void Apply(DependencyObject root)
    {
        string? zh = GetZh(root);
        string? en = GetEn(root);
        if (!string.IsNullOrEmpty(zh) && en != null)
        {
            string text = Chinese ? zh : en;
            switch (root)
            {
                case TextBlock block:
                    block.Text = text;
                    break;
                case ContentControl control when control.Content is string:
                    control.Content = text;
                    break;
            }
        }
        foreach (object child in LogicalTreeHelper.GetChildren(root))
        {
            if (child is DependencyObject next)
            {
                Apply(next);
            }
        }
    }
}
