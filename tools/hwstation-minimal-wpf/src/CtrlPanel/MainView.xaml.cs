using System.IO;
using System.Text;
using System.Windows;
using System.Windows.Controls;
using System.Windows.Input;
using System.Windows.Media;
using Microsoft.Win32;

namespace HwMinimal.CtrlPanel;

public partial class MainView : UserControl
{
    private readonly VendorHwSink _sink = new();
    private readonly ObservedSample[] _ring = new ObservedSample[30];
    private readonly object _ringGate = new();
    private int _ringCount;
    private int _ringGeneration;
    private int _uiPosted;
    private readonly object _life = new();
    private LiveLink? _link;
    private TcpByteTransport? _transport;
    private CancellationTokenSource? _run;
    private HwFrequenceParse _config;
    private PanelSettings _settings = new();
    private DateTime? _watchFrom;
    private TimeSpan _watchDone;
    private readonly System.Windows.Threading.DispatcherTimer _watch = new() { Interval = TimeSpan.FromSeconds(1) };
    private readonly System.Windows.Threading.DispatcherTimer _flow = new() { Interval = TimeSpan.FromMilliseconds(80) };
    private double _flowPhase;
    private bool? _heatConfirmed;
    private bool? _valveOpen;
    private bool _igniting;
    private bool _deviceAcq;
    private string _inletDeviceSet = "";
    private string _detectorDeviceSet = "";
    private bool _fanSpin;
    private bool _gasOk;
    private bool _settingsUnlocked;
    private bool _chinese = true;
    private int _page;
    private string _statusZh = "就绪";
    private string _statusEn = "Ready";
    private bool _zoneFault;
    private string _fanKey = "unknown";
    private string _ventKey = "unknown";
    private string _ovenZh = "";
    private string _ovenEn = "";
    private string _pidZh = "";
    private string _pidEn = "";
    private string _eventZh = "立即触发和开始分析都不会驱动这六路输出。";
    private string _eventEn = "Trigger Now and analysis start do not drive these six outputs.";
    private string _detZh = "火焰 —    电流 —";
    private string _detEn = "Flame —    I —";
    private string _paramZh = "尚未保存配置";
    private string _paramEn = "Not saved yet";
    private readonly ComboBox[] _channelBoxes = new ComboBox[ChannelMap.Count];
    private string? _owner;
    private readonly System.Text.StringBuilder _pin = new();
    private const string SettingsPin = "888888";
    private readonly HomePollGate _homePoll = new();
    private readonly GcDeviceScanner _scanner = new();
    private string _scanZh = "";
    private string _scanEn = "";

    public MainView()
    {
        InitializeComponent();
        _settings = PanelSettings.Load(SettingsPath());
        _chinese = _settings.Chinese;
        Loc.Chinese = _chinese;
        AdoptDllBesideExe();
        HostBox.Text = _settings.Host;
        PortBox.Text = _settings.Port.ToString(System.Globalization.CultureInfo.InvariantCulture);
        AcceptBox.IsChecked = _settings.RiskAcknowledged;
        SamplingBox.Text = _settings.SamplingTime;
        _paramZh = _settings.ParamsSaved ? "已保存" : "尚未保存配置";
        _paramEn = _settings.ParamsSaved ? "Saved" : "Not saved yet";
        BuildEventChannels();
        LoadTimeEvents();
        PaintEventTable();
        ReloadEvents();
        RefreshQuietStatus();
        StatusText.Text = Loc.S("就绪", "Ready");
        PlaceSchematic();
        ShowPage(0);
        ShowSettings(0);
        ApplyLanguage(save: false);
        Unloaded += (_, _) => Shutdown();
        _watch.Tick += (_, _) =>
        {
            ShowWatch();
            RefreshMainActions();
        };
        _flow.Tick += (_, _) => MoveGasDots();
    }

    private void Connect_Click(object sender, RoutedEventArgs e)
    {
        if (_run != null)
        {
            SetStatus("已经在连接或已连上。未再次连接。");
            return;
        }
        RememberSettings();
        if (!int.TryParse(PortBox.Text.Trim(), out int port))
        {
            SetStatus("端口不正确");
            return;
        }
        var cts = new CancellationTokenSource();
        lock (_life)
        {
            _run = cts;
        }
        _ = ConnectAsync(HostBox.Text, port, cts);
    }

    private async Task ConnectAsync(string host, int port, CancellationTokenSource cts)
    {
        try
        {
            TcpByteTransport transport = await TcpByteTransport.ConnectAsync(host, port, cts.Token);
            var link = new LiveLink(transport, _sink);
            link.Status += OnStatus;
            link.Sample += OnSample;
            ArmAnalysis(link);
            bool abandoned = false;
            lock (_life)
            {
                if (_run != cts)
                {
                    abandoned = true;
                }
                else
                {
                    _transport = transport;
                    _link = link;
                }
            }
            if (abandoned)
            {
                await transport.DisposeAsync();
                return;
            }
            SetStatus("正在连接");
            await link.RunAsync(cts.Token);
        }
        catch (Exception ex) when (ex is not OperationCanceledException)
        {
            SetStatus("没有连上：" + ex.Message);
        }
        finally
        {
            await ReleaseAsync();
        }
    }

    private async void Disconnect_Click(object sender, RoutedEventArgs e)
    {
        await ReleaseAsync();
        SetStatus("已断开");
    }

    public void Shutdown() => _scanner.Dispose();

    private async void Scan_Click(object sender, RoutedEventArgs e)
    {
        if (_scanner.IsScanning)
        {
            return;
        }
        int preferred = 0;
        if (int.TryParse(PortBox.Text.Trim(), System.Globalization.NumberStyles.Integer, System.Globalization.CultureInfo.InvariantCulture, out int parsed) && parsed is >= 1 and <= 65535)
        {
            preferred = parsed;
        }
        ScanButton.IsEnabled = false;
        DeviceList.Items.Clear();
        ShowScan("正在扫描设备...", "Scanning for devices...");
        Task<IReadOnlyList<GcDeviceEndpoint>>? scan = _scanner.TryScanAsync(preferred);
        if (scan == null)
        {
            ScanButton.IsEnabled = true;
            return;
        }
        try
        {
            IReadOnlyList<GcDeviceEndpoint> found = await scan;
            DeviceList.Items.Clear();
            foreach (GcDeviceEndpoint endpoint in found)
            {
                DeviceList.Items.Add(endpoint.ToDisplayString());
            }
            if (found.Count == 0)
            {
                ShowScan("未发现设备，请检查网络或端口", "No devices found. Check network or port.");
            }
            else
            {
                ShowScan("发现 " + found.Count.ToString(System.Globalization.CultureInfo.InvariantCulture) + " 台设备", "Found " + found.Count.ToString(System.Globalization.CultureInfo.InvariantCulture) + " device(s)");
            }
        }
        catch (OperationCanceledException)
        {
        }
        catch (Exception ex)
        {
            ShowScan("扫描失败: " + ex.Message, "Scan failed: " + ex.Message);
        }
        finally
        {
            ScanButton.IsEnabled = true;
        }
    }

    private void DeviceList_DoubleClick(object sender, MouseButtonEventArgs e)
    {
        if (e.OriginalSource is not DependencyObject source)
        {
            return;
        }
        if (ItemsControl.ContainerFromElement(DeviceList, source) is not ListBoxItem item || item.Content is not string text)
        {
            return;
        }
        if (!GcDeviceEndpoint.TryParse(text, out GcDeviceEndpoint endpoint))
        {
            return;
        }
        HostBox.Text = endpoint.Host;
        PortBox.Text = endpoint.Port.ToString(System.Globalization.CultureInfo.InvariantCulture);
    }

    private void ShowScan(string zh, string en)
    {
        _scanZh = zh;
        _scanEn = en;
        ScanStatus.Text = Loc.S(zh, en);
    }

    private void OnStatus(string text)
    {
        Dispatcher.BeginInvoke(() =>
        {
            SetStatus(text);
            RefreshMainActions();
            if (!text.Contains("HELLO_OK", StringComparison.Ordinal) || !_homePoll.NoteHelloOk())
            {
                return;
            }
            _owner = "PC";
            RefreshMainActions();
            CancellationToken token = CancellationToken.None;
            lock (_life)
            {
                if (_run != null)
                {
                    token = _run.Token;
                }
            }
            _ = PollHomeAsync(token);
        });
    }

    private void OnSample(ObservedSample sample)
    {
        lock (_ringGate)
        {
            if (_ringCount < _ring.Length)
            {
                _ring[_ringCount++] = sample;
            }
            else
            {
                Array.Copy(_ring, 1, _ring, 0, _ring.Length - 1);
                _ring[^1] = sample;
            }
            _ringGeneration++;
        }
        if (Interlocked.CompareExchange(ref _uiPosted, 1, 0) != 0)
        {
            return;
        }
        Dispatcher.BeginInvoke(FlushSamples);
    }

    private void FlushSamples()
    {
        ObservedSample[] copy;
        int seen;
        lock (_ringGate)
        {
            copy = _ring.Take(_ringCount).ToArray();
            seen = _ringGeneration;
        }
        _ = copy;
        Interlocked.Exchange(ref _uiPosted, 0);
        bool more;
        lock (_ringGate)
        {
            more = _ringGeneration != seen;
        }
        if (more && Interlocked.CompareExchange(ref _uiPosted, 1, 0) == 0)
        {
            Dispatcher.BeginInvoke(FlushSamples);
        }
    }

    private void SetStatus(string zh, string? en = null)
    {
        if (zh.Contains('{') || zh.Contains("READ_", StringComparison.Ordinal) || zh.Contains("WRITE_", StringComparison.Ordinal) || zh.Contains("GCWS", StringComparison.Ordinal))
        {
            return;
        }
        _statusZh = zh;
        _statusEn = en ?? Loc.EnOf(zh);
        ShowStatusLine();
        RefreshMainActions();
    }

    private void ShowStatusLine()
    {
        StatusText.Text = Loc.S(_statusZh, _statusEn);
        StatusText.Visibility = _statusZh == "就绪" ? Visibility.Collapsed : Visibility.Visible;
    }

    private static bool HasFault(string json) => JsonFields.TryNumber(json, "fault", out double fault) && fault != 0;

    private async Task ReleaseAsync()
    {
        CancellationTokenSource? run;
        TcpByteTransport? transport;
        lock (_life)
        {
            run = _run;
            _run = null;
            transport = _transport;
            _transport = null;
            _link = null;
        }
        _homePoll.NoteDisconnected();
        _heatConfirmed = null;
        _zoneFault = false;
        _owner = null;
        _deviceAcq = false;
        _valveOpen = null;
        _igniting = false;
        _fanSpin = false;
        _gasOk = false;
        H2Value.Text = "—";
        AirValue.Text = "—";
        H2Value.Foreground = Freeze("#7E8C9E");
        AirValue.Foreground = Freeze("#7E8C9E");
        if (run != null)
        {
            await run.CancelAsync();
            run.Dispose();
        }
        if (transport != null)
        {
            await transport.DisposeAsync();
        }
        _ = Dispatcher.BeginInvoke(RefreshMainActions);
    }

    private void OpenSettings_Click(object sender, RoutedEventArgs e)
    {
        ShowPage(5);
    }

    private void Nav_Click(object sender, RoutedEventArgs e)
    {
        if (sender is Button button && int.TryParse(button.Tag as string, out int index))
        {
            ShowPage(index);
        }
    }

    private void SettingTab_Click(object sender, RoutedEventArgs e)
    {
        if (sender is Button button && int.TryParse(button.Tag as string, out int index))
        {
            ShowSettings(index);
        }
    }

    private void ShowPage(int index)
    {
        _page = index;
        if (index != 5)
        {
            _settingsUnlocked = false;
            _pin.Clear();
            PaintPin();
        }
        Grid[] pages = { PageMain, PageInlet, PageOven, PageDetector, PageEvents, PageSettings };
        NavIcon[] icons = { NavIcon0, NavIcon1, NavIcon2, NavIcon3, NavIcon4, NavIcon5 };
        TextBlock[] labels = { NavLabel0, NavLabel1, NavLabel2, NavLabel3, NavLabel4, NavLabel5 };
        string[] chinese = { "主界面", "进样", "柱箱", "检测器", "事件", "设置" };
        string[] english = { "Main", "Inlet", "Oven", "Detector", "Events", "Settings" };
        var steel = new SolidColorBrush(Color.FromRgb(0x3D, 0x63, 0x8A));
        var muted = new SolidColorBrush(Color.FromRgb(0x7E, 0x8C, 0x9E));
        steel.Freeze();
        muted.Freeze();
        for (int i = 0; i < pages.Length; i++)
        {
            bool on = i == index;
            pages[i].Visibility = on ? Visibility.Visible : Visibility.Collapsed;
            icons[i].Active = on;
            labels[i].Text = _chinese ? chinese[i] : english[i];
            labels[i].Foreground = on ? steel : muted;
            labels[i].FontWeight = on ? FontWeights.Bold : FontWeights.Normal;
        }
        SettingsLock.Visibility = index == 5 && !_settingsUnlocked ? Visibility.Visible : Visibility.Collapsed;
    }

    private void ShowSettings(int index)
    {
        StackPanel[] panes = { SettingsPid, SettingsParams, SettingsComm, SettingsLog };
        Button[] tabs = { SettingTab0, SettingTab1, SettingTab2, SettingTab3 };
        var ink = new SolidColorBrush(Color.FromRgb(0x3D, 0x63, 0x8A));
        var slate = new SolidColorBrush(Color.FromRgb(0x4E, 0x5C, 0x6B));
        var idle = new SolidColorBrush(Color.FromRgb(0xEC, 0xEF, 0xF2));
        ink.Freeze();
        slate.Freeze();
        idle.Freeze();
        for (int i = 0; i < panes.Length; i++)
        {
            bool on = i == index;
            panes[i].Visibility = on ? Visibility.Visible : Visibility.Collapsed;
            tabs[i].Foreground = on ? Brushes.White : slate;
            tabs[i].Background = on ? ink : idle;
        }
    }

    private void AnalysisToggle_Click(object sender, RoutedEventArgs e)
    {
        ActionFace face = PanelActions.Analysis(_link?.AnalysisPhase, _deviceAcq);
        if (face.Role == PanelActions.Stop)
        {
            StopAnalysis_Click(sender, e);
        }
        else if (face.Role == PanelActions.Start)
        {
            StartAnalysis_Click(sender, e);
        }
        RefreshMainActions();
    }

    private async void HeatToggle_Click(object sender, RoutedEventArgs e)
    {
        ActionFace face = PanelActions.Heat(_link != null, _heatConfirmed, _gasOk);
        if (face.Role == PanelActions.None)
        {
            Note("两路气压未在 3 秒内都 ≥ 0.1 MPa，未发送加热启动。");
            return;
        }
        if (_link == null)
        {
            Note("未连接。已发送的停止不会把温控记成关闭。");
            if (face.Role == PanelActions.Stop)
            {
                _heatConfirmed = null;
            }
            RefreshMainActions();
            return;
        }
        if (face.Role == PanelActions.Stop)
        {
            bool inlet = Accepted(await SendLine("STOP_INLET_HEAT", null));
            bool detector = Accepted(await SendLine("STOP_DETECTOR_HEAT", null));
            bool oven = Accepted(await SendLine("STOP_OVEN_CONTROL", null));
            _heatConfirmed = PanelActions.HeatAfterStop(inlet && detector && oven);
        }
        else if (face.Role == PanelActions.Start)
        {
            if (string.IsNullOrWhiteSpace(InletSet.Text) || string.IsNullOrWhiteSpace(DetSet.Text))
            {
                Note("加热设定是空的，未发送。");
                return;
            }
            string inletSet = InletSet.Text.Trim();
            string detectorSet = DetSet.Text.Trim();
            bool ok = Accepted(await SendLine("WRITE_ZONE_SELECT", "{\"sel\":\"7\"}"));
            ok = Accepted(await SendLine("WRITE_INLET_TEMP", "{\"setpoint\":\"" + inletSet + "\"}")) && ok;
            ok = Accepted(await SendLine("WRITE_DETECTOR_TEMP", "{\"setpoint\":\"" + detectorSet + "\"}")) && ok;
            ok = Accepted(await SendLine("START_INLET_HEAT", null)) && ok;
            ok = Accepted(await SendLine("START_DETECTOR_HEAT", null)) && ok;
            ok = Accepted(await SendLine("START_OVEN_CONTROL", null)) && ok;
            _heatConfirmed = PanelActions.HeatAfterStart(_heatConfirmed, _gasOk, ok);
        }
        RefreshMainActions();
    }

    private async void ValveToggle_Click(object sender, RoutedEventArgs e)
    {
        ActionFace face = PanelActions.Valve(_valveOpen);
        if (_link == null)
        {
            _valveOpen = null;
            Note("未连接，空气阀状态未知，未改记为开或关。");
            RefreshMainActions();
            return;
        }
        string reply = face.Role == PanelActions.ValveOpen
            ? await SendLine("START_FID_VALVES", null)
            : await SendLine("STOP_FID_VALVES", null);
        _valveOpen = PanelActions.ValveAfterReply(_valveOpen, reply, face.Role);
        RefreshMainActions();
    }

    private async void IgniteMain_Click(object sender, RoutedEventArgs e)
    {
        if (_igniting)
        {
            Note("点火进行中。协议没有单独的停止点火命令，关阀不会当作停止点火。");
            return;
        }
        string reply = await SendLine("START_FID_IGNITE", null);
        _igniting = PanelActions.IgnitionAccepted(reply);
        if (!_igniting)
        {
            Note("点火命令没有被接受，可以再试。没有发送停止点火。");
        }
        else
        {
            Note("点火已发出。没有停止点火命令。火焰以随后的状态读取为准，这不是已经着火。");
        }
        RefreshMainActions();
    }

    private static bool Accepted(string reply) => reply.Contains("WRITE_OK", StringComparison.Ordinal);

    private void RefreshMainActions()
    {
        ActionFace analysis = PanelActions.Analysis(_link?.AnalysisPhase, _deviceAcq);
        AnalysisButton.Content = Loc.S(analysis.Text, Loc.EnOf(analysis.Text));
        AnalysisButton.IsEnabled = analysis.Enabled;
        AnalysisButton.Background = Freeze("#3D638A");
        string acq = PanelActions.AnalysisStatus(_link?.AnalysisPhase, _deviceAcq);
        AcqStatusText.Text = Loc.S(acq, Loc.EnOf(acq));
        ActionFace heat = PanelActions.Heat(_link != null, _heatConfirmed, _gasOk);
        HeatButton.Content = Loc.S(heat.Text, Loc.EnOf(heat.Text));
        HeatButton.IsEnabled = heat.Enabled;
        HeatButton.Background = Freeze(heat.Role == PanelActions.None ? "#7E8C9E" : heat.Role == PanelActions.Stop ? "#FF7018" : "#3D638A");
        ActionFace valve = PanelActions.Valve(_valveOpen);
        ValveButton.Content = Loc.S(valve.Text, Loc.EnOf(valve.Text));
        ValveButton.IsEnabled = valve.Enabled;
        ValveButton.Background = Freeze(_valveOpen == true ? "#FF7018" : "#3D638A");
        ActionFace ignite = PanelActions.Ignition(_igniting);
        IgniteButton.Content = Loc.S(ignite.Text, Loc.EnOf(ignite.Text));
        IgniteButton.IsEnabled = ignite.Enabled;
        IgniteButton.Background = Freeze(ignite.Enabled ? "#FF7018" : "#7E8C9E");
        bool zoneStop = _heatConfirmed != false;
        string zoneText = Loc.S(zoneStop ? "停止" : "启动", zoneStop ? "Stop" : "Start");
        InletHeatButton.Content = zoneText;
        DetectorHeatButton.Content = zoneText;
        InletHeatButton.Background = Freeze(zoneStop ? "#FF7018" : "#3D638A");
        DetectorHeatButton.Background = Freeze(zoneStop ? "#FF7018" : "#3D638A");
        PaintLinkLamp();
    }

    private void PaintLinkLamp()
    {
        bool linked = _link != null;
        bool other = linked && _owner != null && !_owner.Equals("PC", StringComparison.OrdinalIgnoreCase);
        if (!linked)
        {
            MonitorBezel.Background = Freeze("#2E343C");
            MonitorBezel.BorderBrush = Freeze("#7E8C9E");
            MonitorNeck.Background = Freeze("#7E8C9E");
            MonitorBase.Background = Freeze("#7E8C9E");
            LinkMonitor.ToolTip = Loc.S("未联机", "Offline");
        }
        else if (other)
        {
            MonitorBezel.Background = Freeze("#FF9A28");
            MonitorBezel.BorderBrush = Freeze("#A84E0C");
            MonitorNeck.Background = Freeze("#A84E0C");
            MonitorBase.Background = Freeze("#A84E0C");
            LinkMonitor.ToolTip = Loc.S("写锁不在本面板", "Write lock is not this panel");
        }
        else
        {
            MonitorBezel.Background = Freeze("#1ABC5E");
            MonitorBezel.BorderBrush = Freeze("#10763E");
            MonitorNeck.Background = Freeze("#10763E");
            MonitorBase.Background = Freeze("#10763E");
            LinkMonitor.ToolTip = Loc.S("本机可控", "This panel can control");
        }
        ReadyDot.Fill = Freeze(linked && !_zoneFault ? "#1ABC5E" : "#BAC4D0");
        FaultDot.Fill = Freeze(_zoneFault ? "#EB5384" : "#BAC4D0");
        LinkText.Text = Loc.S(linked ? "已连接" : "未连接", linked ? "Connected" : "Not connected");
        LinkText.Foreground = Freeze(linked ? "#128A46" : "#7E8C9E");
        CommPill.Background = Freeze(linked ? "#E8F8ED" : "#EEF0F3");
    }

    private static System.Windows.Media.SolidColorBrush Freeze(string hex)
    {
        var brush = new System.Windows.Media.SolidColorBrush((System.Windows.Media.Color)System.Windows.Media.ColorConverter.ConvertFromString(hex));
        brush.Freeze();
        return brush;
    }

    private void ArmAnalysis(LiveLink link)
    {
        string? text = ReadFrequenceText();
        string dll = string.IsNullOrWhiteSpace(_settings.DllPath)
            ? VendorDllIdentity.FixedPath(AppContext.BaseDirectory)
            : _settings.DllPath;
        DailyPrepResult prep = DailyPrep.Evaluate(_settings, text != null, text, dll);
        if (!prep.Ok)
        {
            return;
        }
        if (!_sink.IsReady && _sink.Load(prep.DllPath).Length != 0)
        {
            return;
        }
        link.NoteAnalysisConfig(prep.Frequence);
    }

    private async void StartAnalysis_Click(object sender, RoutedEventArgs e)
    {
        RememberSettings();
        string home = _settings.EffectiveHome;
        string freqPath = Path.Combine(home, "HWFrequence.txt");
        bool exists = false;
        string? text = null;
        try
        {
            exists = File.Exists(freqPath);
            if (exists)
            {
                text = File.ReadAllText(freqPath);
            }
        }
        catch (Exception ex)
        {
            Note("读取频率文件失败，未修改它：" + ex.Message);
            return;
        }
        string dll = string.IsNullOrWhiteSpace(_settings.DllPath)
            ? VendorDllIdentity.FixedPath(AppContext.BaseDirectory)
            : _settings.DllPath;
        DailyPrepResult prep = DailyPrep.Evaluate(_settings, exists, text, dll);
        PaintPcStatus();
        if (!prep.Ok)
        {
            Note(BlockReason(_settings, exists, text, dll));
            return;
        }
        if (!_sink.IsReady)
        {
            string loaded = _sink.Load(prep.DllPath);
            if (loaded.Length != 0)
            {
                Note("未找到 HWSendData.dll");
                CommStatus.Text = "未找到 HWSendData.dll";
                return;
            }
        }
        _config = prep.Frequence;
        if (_link == null)
        {
            if (_run != null)
            {
                Note("正在连接，尚未开始分析。");
                return;
            }
            var cts = new CancellationTokenSource();
            lock (_life)
            {
                _run = cts;
            }
            await ConnectAsync(_settings.Host, _settings.Port, cts);
        }
        _link?.RequestStartAnalysis(prep.Frequence, true);
        Note("已请求开始分析。设备确认后通知 HW 绘图，再转发真实点。");
    }

    private void SaveSettings_Click(object sender, RoutedEventArgs e)
    {
        RememberSettings();
        RefreshQuietStatus();
        Note("已保存");
    }

    private void RememberSettings()
    {
        _settings.Host = HostBox.Text.Trim();
        _settings.Port = int.TryParse(PortBox.Text.Trim(), out int port) ? port : 0;
        _settings.RiskAcknowledged = AcceptBox.IsChecked == true;
        AdoptDllBesideExe();
        _settings.Save(SettingsPath());
    }

    private static string SettingsPath() => Path.Combine(AppContext.BaseDirectory, "panel.settings");

    private void StopAnalysis_Click(object sender, RoutedEventArgs e)
    {
        if (_link == null)
        {
            Note("未连接，未停止分析。这不是停热。");
            return;
        }
        _link.RequestStopAnalysis();
        Note("已请求停止分析。这不是停止温控。");
    }

    private async Task PollHomeAsync(CancellationToken token)
    {
        try
        {
            while (!token.IsCancellationRequested && _homePoll.Active)
            {
                await RefreshHomeAsync(true, token);
                await Task.Delay(HomePoll.IntervalMs, token);
            }
        }
        catch (OperationCanceledException)
        {
        }
    }

    private async void ReadTemps_Click(object sender, RoutedEventArgs e)
    {
        await RefreshHomeAsync(false, CancellationToken.None);
    }

    private async Task RefreshHomeAsync(bool quiet, CancellationToken token)
    {
        if (quiet && !_homePoll.Active)
        {
            return;
        }
        string oven = await SendLine("READ_OVEN_TEMP", null, quiet, token);
        string inlet = await SendLine("READ_INLET_TEMP", null, quiet, token);
        string detector = await SendLine("READ_DETECTOR_TEMP", null, quiet, token);
        string gas = await SendLine("READ_GAS_PRESSURE", null, quiet, token);
        string fid = await SendLine("READ_FID_STATUS", null, quiet, token);
        string control = await SendLine("READ_CONTROL_STATUS", null, quiet, token);
        bool? heat = HomePoll.HeatFlag(control);
        if (heat != null && _link != null && (!quiet || _homePoll.Active))
        {
            _heatConfirmed = heat;
        }
        if (JsonFields.TryToken(control, "owner", out string owner))
        {
            _owner = owner.Trim().Trim('"');
        }
        if (JsonFields.TryBool(control, "acq", out bool deviceAcq))
        {
            _deviceAcq = deviceAcq;
        }
        _zoneFault = HasFault(oven) || HasFault(inlet) || HasFault(detector);
        if (fid.Contains('{', StringComparison.Ordinal))
        {
            ApplyFidRead(fid, !fid.Contains("WRITE_FAIL", StringComparison.Ordinal) && !fid.Contains("未连接", StringComparison.Ordinal));
        }
        if (gas.Contains("\"h2\"", StringComparison.Ordinal) || gas.Contains("\"adc1\"", StringComparison.Ordinal))
        {
            PaintGas(gas);
            bool h2Known = JsonFields.TryNumber(gas, "h2", out double h2Now) || JsonFields.TryNumber(gas, "adc1", out h2Now);
            bool airKnown = JsonFields.TryNumber(gas, "air", out double airNow) || JsonFields.TryNumber(gas, "adc2", out airNow);
            long gasNow = Environment.TickCount64;
            _link?.NoteGas(h2Known ? h2Now : null, airKnown ? airNow : null, gasNow);
            _gasOk = GasSupply.BlockReason(h2Known ? h2Now : null, airKnown ? airNow : null, gasNow, gasNow) == null;
        }
        if (!oven.Contains('{') && !inlet.Contains('{') && !detector.Contains('{'))
        {
            RefreshMainActions();
            return;
        }
        bool flame = JsonFields.TryNumber(fid, "flame", out double flameValue) && flameValue != 0;
        FlameImage.Visibility = flame ? Visibility.Visible : Visibility.Collapsed;
        TempCards.Face inletFace = TempCards.Describe(TempCards.Role.Inlet, inlet, _heatConfirmed);
        TempCards.Face detectorFace = TempCards.Describe(TempCards.Role.Detector, detector, _heatConfirmed);
        PaintTemp(InletBorder, InletActual, InletSetText, InletStatus, inletFace);
        PaintTemp(DetBorder, DetActual, DetSetText, DetStatus, detectorFace);
        InletPageActual.Text = inletFace.Actual;
        InletPageStatus.Text = Loc.S(inletFace.Status, Loc.EnOf(inletFace.Status));
        InletPageStatus.Foreground = Brushes.White;
        ((Border)InletPageStatus.Parent).Background = Freeze(inletFace.StatusColor);
        DetPageActual.Text = detectorFace.Actual;
        DetPageStatus.Text = Loc.S(detectorFace.Status, Loc.EnOf(detectorFace.Status));
        DetPageStatus.Foreground = Brushes.White;
        ((Border)DetPageStatus.Parent).Background = Freeze(detectorFace.StatusColor);
        PaintTemp(OvenBorder, OvenActual, OvenSet, OvenStatus, TempCards.Describe(TempCards.Role.Oven, oven, _heatConfirmed));
        ShowDeviceSet(InletSet, ref _inletDeviceSet, inlet);
        ShowDeviceSet(DetSet, ref _detectorDeviceSet, detector);
        if (JsonFields.TryNumber(oven, "fan", out double fan))
        {
            _fanSpin = fan != 0;
            _fanKey = _fanSpin ? "run" : "stop";
            ApplyFanVentWords();
            if (!_fanSpin)
            {
                FanRotate.Angle = 0;
            }
        }
        else
        {
            _fanSpin = false;
            FanRotate.Angle = 0;
            _fanKey = "unknown";
            ApplyFanVentWords();
        }
        if (JsonFields.TryNumber(oven, "vent", out double vent))
        {
            VentDoorRotate.Angle = vent != 0 ? -64 : 0;
            _ventKey = vent != 0 ? "open" : "closed";
            ApplyFanVentWords();
        }
        else
        {
            VentDoorRotate.Angle = 0;
            _ventKey = "unknown";
            ApplyFanVentWords();
        }
        bool h2Ok = JsonFields.TryNumber(gas, "h2", out double h2) || JsonFields.TryNumber(gas, "adc1", out h2);
        bool airOk = JsonFields.TryNumber(gas, "air", out double air) || JsonFields.TryNumber(gas, "adc2", out air);
        long now = Environment.TickCount64;
        _link?.NoteGas(h2Ok ? h2 : null, airOk ? air : null, now);
        string? block = GasSupply.BlockReason(h2Ok ? h2 : null, airOk ? air : null, now, now);
        _gasOk = block == null;
        bool flow = _gasOk;
        GasDotA.Visibility = flow ? Visibility.Visible : Visibility.Collapsed;
        GasDotB.Visibility = flow ? Visibility.Visible : Visibility.Collapsed;
        if (flow)
        {
            _flow.Start();
        }
        else
        {
            _flow.Stop();
        }
        H2Value.Foreground = Freeze(h2Ok ? "#3D638A" : "#7E8C9E");
        AirValue.Foreground = Freeze(airOk ? "#3D638A" : "#7E8C9E");
        if (JsonFields.Has(oven, "fault") && JsonFields.TryNumber(oven, "fault", out double fault) && fault != 0)
        {
            EventLog.Report(EventPath(), "oven-fault", "柱箱故障", "READ_OVEN_TEMP fault=" + fault.ToString(System.Globalization.CultureInfo.InvariantCulture));
        }
        if (JsonFields.Has(inlet, "valid") && JsonFields.TryNumber(inlet, "valid", out double valid) && valid == 0)
        {
            EventLog.Report(EventPath(), "inlet-sensor", "进样口温度无效", "READ_INLET_TEMP valid=0。这是记录，没有另发命令。");
        }
        ReloadEvents();
        RefreshMainActions();
    }

    private static void PaintTemp(Border card, TextBlock actual, TextBlock setpoint, TextBlock status, TempCards.Face face)
    {
        actual.Text = face.Actual;
        setpoint.Text = Loc.Chinese ? face.Setpoint : face.Setpoint.Replace("设定℃", "Set °C");
        status.Text = Loc.S(face.Status, Loc.EnOf(face.Status));
        status.Foreground = Freeze(face.StatusColor);
        card.Background = Freeze(face.Fill);
        card.BorderBrush = Freeze(face.Stroke);
    }

    private static void ShowDeviceSet(TextBox box, ref string remembered, string json)
    {
        if (!JsonFields.TryNumber(json, "setpoint", out double set) || set <= 0 || !double.IsFinite(set))
        {
            return;
        }
        string text = set.ToString("0.0", System.Globalization.CultureInfo.InvariantCulture);
        if (string.IsNullOrWhiteSpace(box.Text) || box.Text.Trim() == remembered)
        {
            box.Text = text;
        }
        remembered = text;
    }

    private void PaintGas(string gas)
    {
        bool h2Ok = JsonFields.TryNumber(gas, "h2", out double h2) || JsonFields.TryNumber(gas, "adc1", out h2);
        bool airOk = JsonFields.TryNumber(gas, "air", out double air) || JsonFields.TryNumber(gas, "adc2", out air);
        H2Value.Text = TempCards.FormatMpa(h2Ok ? h2 : null);
        AirValue.Text = TempCards.FormatMpa(airOk ? air : null);
        CarrierValue.Text = "\u2014";
    }

    private void ApplyFidRead(string fid, bool readReachedDevice)
    {
        _valveOpen = PanelActions.ValveAfterRead(_valveOpen, fid, readReachedDevice);
        bool busy = JsonFields.TryBool(fid, "busy", out bool busyFlag) && busyFlag;
        bool stateIgniting = JsonFields.TryToken(fid, "state", out string state) && state.Equals("igniting", StringComparison.OrdinalIgnoreCase);
        _igniting = busy || stateIgniting;
        bool flame = JsonFields.TryNumber(fid, "flame", out double flameValue) && flameValue != 0;
        FlameImage.Visibility = flame ? Visibility.Visible : Visibility.Collapsed;
        FilamentImage.Visibility = _igniting && !flame ? Visibility.Visible : Visibility.Collapsed;
    }

    private async void ReadProgram_Click(object sender, RoutedEventArgs e)
    {
        string reply = await SendLine("READ_OVEN_PROGRAM", null);
        if (!TryFillOven(reply))
        {
            ShowOven("未读到升温程序");
            return;
        }
        ShowOven("已读取");
    }

    private async void WriteProgram_Click(object sender, RoutedEventArgs e)
    {
        if (!OvenHasEntry())
        {
            ShowOven("升温程序是空的");
            Note("升温程序是空的，未发送。");
            return;
        }
        var rows = new StringBuilder();
        for (int index = 0; index < 8; index++)
        {
            string temperature = OvenTemp(index);
            string hold = OvenHold(index);
            string rate = index == 0 ? "0" : OvenRate(index);
            if (index > 0 && !IsNumber(rate) && (temperature.Length > 0 || hold.Length > 0))
            {
                ShowOven("第 " + (index + 1) + " 阶缺少速率", "Stage " + (index + 1) + " needs a rate");
                return;
            }
            if (temperature.Length > 0 && !IsNumber(temperature))
            {
                ShowOven("温度不是数字");
                return;
            }
            if (hold.Length > 0 && !IsNumber(hold))
            {
                ShowOven("保持不是数字");
                return;
            }
            if (index > 0)
            {
                rows.Append(',');
            }
            rows.Append("{\"row\":\"" + index + "\",\"rate\":\"" + (rate.Length == 0 ? "0" : rate) + "\",\"temperature\":\"" + (temperature.Length == 0 ? "0" : temperature) + "\",\"holdTime\":\"" + (hold.Length == 0 ? "0" : hold) + "\"}");
        }
        string json = "{\"maxTemperature\":\"" + BlankZero(OvenMax.Text) + "\",\"equilibriumTime\":\"" + BlankZero(OvenEquil.Text) + "\",\"equilibriumStableSec\":\"" + BlankZero(OvenStable.Text) + "\",\"loop\":\"" + (OvenLoop.IsChecked == true ? "1" : "0") + "\",\"rows\":[" + rows + "]}";
        string reply = await SendLine("WRITE_OVEN_PROGRAM", json);
        ShowOven(reply.Contains("WRITE_OK", StringComparison.Ordinal) ? "已写入" : "未写入");
    }

    private void ResetProgram_Click(object sender, RoutedEventArgs e)
    {
        OvenMax.Text = "";
        OvenEquil.Text = "";
        OvenStable.Text = "";
        OvenLoop.IsChecked = false;
        for (int i = 0; i < 8; i++)
        {
            if (i > 0)
            {
                OvenRateBox(i).Text = "";
            }
            OvenTempBox(i).Text = "";
            OvenHoldBox(i).Text = "";
        }
        ShowOven("");
    }

    private async void ReadDetector_Click(object sender, RoutedEventArgs e)
    {
        string gas = await SendLine("READ_GAS_PRESSURE", null);
        string fid = await SendLine("READ_FID_STATUS", null);
        bool h2Ok = JsonFields.TryNumber(gas, "h2", out double h2) || JsonFields.TryNumber(gas, "adc1", out h2);
        bool airOk = JsonFields.TryNumber(gas, "air", out double air) || JsonFields.TryNumber(gas, "adc2", out air);
        long now = Environment.TickCount64;
        _link?.NoteGas(h2Ok ? h2 : null, airOk ? air : null, now);
        string? block = GasSupply.BlockReason(h2Ok ? h2 : null, airOk ? air : null, now, now);
        _gasOk = block == null;
        ApplyFidRead(fid, !fid.Contains("未连接", StringComparison.Ordinal));
        ShowDet("火焰 " + JsonFields.Show(fid, "flame") + "    电流 " + JsonFields.Show(fid, "currentPa") + " pA",
            "Flame " + JsonFields.Show(fid, "flame") + "    I " + JsonFields.Show(fid, "currentPa") + " pA");
        RefreshMainActions();
    }

    private async void Ignite_Click(object sender, RoutedEventArgs e)
    {
        string reply = await SendLine("START_FID_IGNITE", null);
        _igniting = PanelActions.IgnitionAccepted(reply);
        ShowDet(_igniting ? "点火已发出" : "点火没有被接受", _igniting ? "Ignition sent" : "Ignition was not accepted");
        RefreshMainActions();
    }

    private async void ValveOn_Click(object sender, RoutedEventArgs e)
    {
        string reply = await SendLine("START_FID_VALVES", null);
        _valveOpen = PanelActions.ValveAfterReply(_valveOpen, reply, PanelActions.ValveOpen);
        ShowDet(Accepted(reply) ? "已请求打开空气阀" : "打开空气阀没有被接受", Accepted(reply) ? "Open air valve requested" : "Open air valve was not accepted");
        RefreshMainActions();
    }

    private async void ValveOff_Click(object sender, RoutedEventArgs e)
    {
        string reply = await SendLine("STOP_FID_VALVES", null);
        _valveOpen = PanelActions.ValveAfterReply(_valveOpen, reply, PanelActions.ValveClose);
        ShowDet(Accepted(reply) ? "已请求关闭空气阀" : "关闭空气阀没有被接受", Accepted(reply) ? "Close air valve requested" : "Close air valve was not accepted");
        RefreshMainActions();
    }
    private async void AutoIgnite_Checked(object sender, RoutedEventArgs e)
    {
        string reply = await SendLine("FID_AUTO_ON", null);
        ShowDet(reply.Contains("WRITE_OK", StringComparison.Ordinal) ? "自动点火已打开" : "未打开",
            reply.Contains("WRITE_OK", StringComparison.Ordinal) ? "Auto ignition on" : "Not turned on");
    }

    private async void AutoIgnite_Unchecked(object sender, RoutedEventArgs e)
    {
        string reply = await SendLine("FID_AUTO_OFF", null);
        ShowDet(reply.Contains("WRITE_OK", StringComparison.Ordinal) ? "自动点火已关闭" : "未关闭",
            reply.Contains("WRITE_OK", StringComparison.Ordinal) ? "Auto ignition off" : "Not turned off");
    }

    private async void WriteInletSet_Click(object sender, RoutedEventArgs e)
    {
        if (string.IsNullOrWhiteSpace(InletSet.Text))
        {
            Note("进样设定是空的，未发送。");
            return;
        }
        string inletReply = await SendLine("WRITE_INLET_TEMP", "{\"setpoint\":\"" + InletSet.Text.Trim() + "\"}");
        Note(Accepted(inletReply) ? "进样设定已写入" : "进样设定没有写入");
    }

    private async void WriteDetectorSet_Click(object sender, RoutedEventArgs e)
    {
        if (string.IsNullOrWhiteSpace(DetSet.Text))
        {
            Note("检测器设定是空的，未发送。");
            return;
        }
        string detectorReply = await SendLine("WRITE_DETECTOR_TEMP", "{\"setpoint\":\"" + DetSet.Text.Trim() + "\"}");
        Note(Accepted(detectorReply) ? "检测器设定已写入" : "检测器设定没有写入");
    }

    private async void InletHeat_Click(object sender, RoutedEventArgs e) => await ZoneHeat("START_INLET_HEAT", "STOP_INLET_HEAT");

    private async void DetectorHeat_Click(object sender, RoutedEventArgs e) => await ZoneHeat("START_DETECTOR_HEAT", "STOP_DETECTOR_HEAT");

    private async Task ZoneHeat(string start, string stop)
    {
        bool starting = _heatConfirmed == false;
        if (starting && !_gasOk)
        {
            Note("氢气和空气都要在 0.1 MPa 以上且不超过 3 秒，才启动加热。停止不受这一条限制。");
            return;
        }
        string heatReply = await SendLine(starting ? start : stop, null);
        Note(Accepted(heatReply) ? (starting ? "已请求加热" : "已请求停止加热") : "仪器没有接受这一步");
    }

    private void Enroll_Click(object sender, RoutedEventArgs e) => Note(_link == null ? "未连接。" : _link.Engineer.Enroll(EngineerPassword.Password));
    private void Unlock_Click(object sender, RoutedEventArgs e) => Note(_link == null ? "未连接。" : _link.Engineer.Unlock(EngineerPassword.Password));
    private void Lock_Click(object sender, RoutedEventArgs e)
    {
        _link?.Engineer.Lock();
        Note("工程师授权已锁定。");
    }

    private async void ReadPid_Click(object sender, RoutedEventArgs e)
    {
        await ReadPidInto("READ_INLET_PID", InletP, InletI, InletD);
        await ReadPidInto("READ_DETECTOR_PID", DetP, DetI, DetD);
        await ReadPidInto("READ_OVEN_PID", OvenP, OvenI, OvenD);
        ShowPid("已读取");
    }

    private async Task ReadPidInto(string verb, TextBox p, TextBox i, TextBox d)
    {
        string json = await SendLine(verb, null);
        p.Text = JsonFields.Show(json, "kp");
        i.Text = JsonFields.Show(json, "ki");
        d.Text = JsonFields.Show(json, "kd");
        if (p.Text == "未读取到")
        {
            p.Text = "";
            i.Text = "";
            d.Text = "";
            ShowPid("未读到");
        }
    }

    private async void WritePid_Click(object sender, RoutedEventArgs e)
    {
        if (!await WritePidLine("WRITE_INLET_PID", InletP.Text, InletI.Text, InletD.Text))
        {
            return;
        }
        if (!await WritePidLine("WRITE_DETECTOR_PID", DetP.Text, DetI.Text, DetD.Text))
        {
            return;
        }
        if (await WritePidLine("WRITE_OVEN_PID", OvenP.Text, OvenI.Text, OvenD.Text))
        {
            ShowPid("已下载");
        }
    }

    private async Task<bool> WritePidLine(string verb, string p, string i, string d)
    {
        if (!IsNumber(p) || !IsNumber(i) || !IsNumber(d))
        {
            ShowPid("P、I、D 需要三个数");
            return false;
        }
        string reply = await SendLine(verb, "{\"kp\":\"" + p.Trim() + "\",\"ki\":\"" + i.Trim() + "\",\"kd\":\"" + d.Trim() + "\"}");
        bool ok = reply.Contains("WRITE_OK", StringComparison.Ordinal);
        if (!ok)
        {
            ShowPid("未下载");
        }
        return ok;
    }

    private void ClearEvents_Click(object sender, RoutedEventArgs e)
    {
        EventLog.Clear(EventPath());
        ReloadEvents();
    }

    private int _logFilter;

    private void LogFilter_Click(object sender, RoutedEventArgs e)
    {
        if (sender is Button button && int.TryParse(button.Tag as string, out int filter))
        {
            _logFilter = filter;
            ReloadEvents();
        }
    }

    private void ReloadEvents()
    {
        LogRows.Children.Clear();
        int shown = 0;
        int total = 0;
        foreach (PanelEvent item in EventLog.Load(EventPath()))
        {
            total++;
            bool operation = item.Name.Contains("操作", StringComparison.Ordinal);
            if (_logFilter == 1 && operation)
            {
                continue;
            }
            if (_logFilter == 2 && !operation)
            {
                continue;
            }
            shown++;
            var row = new Grid { Height = 32 };
            row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(108) });
            row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(72) });
            row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1, GridUnitType.Star) });
            var time = new TextBlock { Text = item.Time, Margin = new Thickness(12, 0, 0, 0), VerticalAlignment = VerticalAlignment.Center, FontSize = 12 };
            var type = new TextBlock { Text = operation ? Loc.S("操作", "Action") : Loc.S("状态", "Status"), VerticalAlignment = VerticalAlignment.Center, FontSize = 12, Foreground = Freeze("#3D638A") };
            var record = new TextBlock { Text = item.Name + "  " + item.Detail, Margin = new Thickness(8, 0, 8, 0), VerticalAlignment = VerticalAlignment.Center, FontSize = 12, TextTrimming = TextTrimming.CharacterEllipsis };
            Grid.SetColumn(type, 1);
            Grid.SetColumn(record, 2);
            row.Children.Add(time);
            row.Children.Add(type);
            row.Children.Add(record);
            LogRows.Children.Add(row);
        }
        LogCount.Text = total + Loc.S(" 条", " records");
        LogEmpty.Visibility = shown == 0 ? Visibility.Visible : Visibility.Collapsed;
        PaintLogFilters();
    }

    private void PaintLogFilters()
    {
        Button[] filters = { LogFilter0, LogFilter1, LogFilter2 };
        for (int i = 0; i < filters.Length; i++)
        {
            bool on = i == _logFilter;
            filters[i].Foreground = Freeze(on ? "#3D638A" : "#7E8C9E");
            filters[i].Background = Freeze(on ? "#E7EEF4" : "#FFFFFF");
            filters[i].BorderBrush = Freeze(on ? "#3D638A" : "#DAE1EA");
        }
    }

    private static string EventPath() => Path.Combine(AppContext.BaseDirectory, "panel.events");

    private void HomeWatch_Click(object sender, RoutedEventArgs e)
    {
        if (_watch.IsEnabled)
        {
            WatchStop_Click(sender, e);
        }
        else
        {
            WatchStart_Click(sender, e);
        }
        ShowWatch();
    }

    private void WatchStart_Click(object sender, RoutedEventArgs e)
    {
        _watchFrom = DateTime.UtcNow;
        _watch.Start();
        ShowWatch();
    }

    private void WatchStop_Click(object sender, RoutedEventArgs e)
    {
        if (_watchFrom != null)
        {
            _watchDone = DateTime.UtcNow - _watchFrom.Value;
        }
        _watchFrom = null;
        _watch.Stop();
        ShowWatch();
    }

    private void WatchReset_Click(object sender, RoutedEventArgs e)
    {
        _watch.Stop();
        _watchFrom = null;
        _watchDone = TimeSpan.Zero;
        ShowWatch();
    }

    private void LangZh_Click(object sender, RoutedEventArgs e) => SetLanguage(true);

    private void LangEn_Click(object sender, RoutedEventArgs e) => SetLanguage(false);

    private void SetLanguage(bool chinese)
    {
        _chinese = chinese;
        ApplyLanguage(save: true);
    }

    private void PinDigit_Click(object sender, RoutedEventArgs e)
    {
        if (sender is Button button && button.Tag is string digit && _pin.Length < 6)
        {
            _pin.Append(digit);
            PinError.Text = "";
            PaintPin();
        }
    }

    private void PinBack_Click(object sender, RoutedEventArgs e)
    {
        if (_pin.Length > 0)
        {
            _pin.Length -= 1;
        }
        PinError.Text = "";
        PaintPin();
    }

    private void PinClear_Click(object sender, RoutedEventArgs e)
    {
        _pin.Clear();
        PinError.Text = "";
        PaintPin();
    }

    private void PinOk_Click(object sender, RoutedEventArgs e)
    {
        if (_pin.Length != 6 || _pin.ToString() != SettingsPin)
        {
            _pin.Clear();
            PinError.Text = _chinese ? "密码不正确" : "Incorrect PIN";
            PaintPin();
            return;
        }
        _settingsUnlocked = true;
        _pin.Clear();
        PinError.Text = "";
        PaintPin();
        SettingsLock.Visibility = Visibility.Collapsed;
    }

    private void PinLeave_Click(object sender, RoutedEventArgs e) => ShowPage(0);

    private void PaintPin()
    {
        TextBlock[] boxes = { Pin0, Pin1, Pin2, Pin3, Pin4, Pin5 };
        for (int i = 0; i < boxes.Length; i++)
        {
            boxes[i].Text = i < _pin.Length ? "●" : "";
        }
    }

    private void PlaceSchematic()
    {
        SchematicCanvas.Width = SchematicLayout.Width;
        SchematicCanvas.Height = SchematicLayout.Height;
        Put(FidImage, SchematicLayout.Fid);
        Put(InletImage, SchematicLayout.Inlet);
        Put(ColumnImage, SchematicLayout.Column);
        Put(DetBorder, SchematicLayout.DetectorCard);
        Put(InletBorder, SchematicLayout.InletCard);
        Put(OvenBorder, SchematicLayout.OvenCard);
        Put(FanBorder, SchematicLayout.FanCard);
        Put(VentBorder, SchematicLayout.VentCard);
        SchematicLayout.Pt glyph = SchematicLayout.MapUniform(SchematicLayout.Column, SchematicLayout.ColumnPixelsW, SchematicLayout.ColumnPixelsH, 0, SchematicLayout.ColumnGlyphTop);
        ColumnImage.Clip = new System.Windows.Media.RectangleGeometry(new Rect(0, 0, SchematicLayout.Column.W, Math.Max(1, glyph.Y - SchematicLayout.Column.Y)));
        Canvas.SetLeft(ColumnCaption, SchematicLayout.Column.X + SchematicLayout.Column.W / 2 - 20);
        Canvas.SetTop(ColumnCaption, SchematicLayout.Column.Y + SchematicLayout.Column.H * 0.956 - 9);
        var flame = SchematicLayout.MapUniform(SchematicLayout.Fid, SchematicLayout.FidPixelsW, SchematicLayout.FidPixelsH, 287, 150);
        Canvas.SetLeft(FlameImage, flame.X - 16);
        Canvas.SetTop(FlameImage, flame.Y - 16);
        FlameImage.Width = 32;
        FlameImage.Height = 32;
        var filament = SchematicLayout.MapUniform(SchematicLayout.Fid, SchematicLayout.FidPixelsW, SchematicLayout.FidPixelsH, 150, 200);
        Canvas.SetLeft(FilamentImage, filament.X - 14);
        Canvas.SetTop(FilamentImage, filament.Y - 10);
        FilamentImage.Width = 28;
        FilamentImage.Height = 20;
        LeftPipe.Data = Pipe(SchematicLayout.LeftPipe);
        RightPipe.Data = Pipe(SchematicLayout.RightPipe);
        Panel.SetZIndex(LeftPipe, 2);
        Panel.SetZIndex(RightPipe, 2);
    }

    private static void Put(FrameworkElement element, SchematicLayout.Box box)
    {
        Canvas.SetLeft(element, box.X);
        Canvas.SetTop(element, box.Y);
        element.Width = box.W;
        element.Height = box.H;
    }

    private static System.Windows.Media.Geometry Pipe(SchematicLayout.Pt[] points)
    {
        var figure = new System.Windows.Media.PathFigure { StartPoint = new System.Windows.Point(points[0].X, points[0].Y) };
        figure.Segments.Add(new System.Windows.Media.LineSegment(new System.Windows.Point(points[1].X, points[1].Y), true));
        figure.Segments.Add(new System.Windows.Media.LineSegment(new System.Windows.Point(points[2].X, points[2].Y), true));
        figure.Segments.Add(new System.Windows.Media.LineSegment(new System.Windows.Point(points[3].X, points[3].Y), true));
        return new System.Windows.Media.PathGeometry(new[] { figure });
    }

    private void MoveGasDots()
    {
        _flowPhase += 0.04;
        if (_flowPhase > 1)
        {
            _flowPhase -= 1;
        }
        PlaceAlong(GasDotA, SchematicLayout.LeftPipe, _flowPhase);
        PlaceAlong(GasDotB, SchematicLayout.RightPipe, _flowPhase);
        if (_fanSpin)
        {
            FanRotate.Angle = (FanRotate.Angle + 12) % 360;
        }
    }

    private static void PlaceAlong(System.Windows.Shapes.Ellipse dot, SchematicLayout.Pt[] points, double t)
    {
        double total = 0;
        for (int i = 1; i < points.Length; i++)
        {
            total += Distance(points[i - 1].X, points[i - 1].Y, points[i].X, points[i].Y);
        }
        double remain = total * t;
        for (int i = 1; i < points.Length; i++)
        {
            double span = Distance(points[i - 1].X, points[i - 1].Y, points[i].X, points[i].Y);
            if (remain <= span || i == points.Length - 1)
            {
                double f = span <= 0 ? 0 : remain / span;
                Canvas.SetLeft(dot, points[i - 1].X + (points[i].X - points[i - 1].X) * f - 3);
                Canvas.SetTop(dot, points[i - 1].Y + (points[i].Y - points[i - 1].Y) * f - 3);
                return;
            }
            remain -= span;
        }
    }

    private static double Distance(double x0, double y0, double x1, double y1)
    {
        double dx = x0 - x1;
        double dy = y0 - y1;
        return Math.Sqrt(dx * dx + dy * dy);
    }

    private void AdoptDllBesideExe()
    {
        string beside = VendorDllIdentity.FixedPath(AppContext.BaseDirectory);
        if (VendorDllIdentity.Describe(beside).Length == 0)
        {
            _settings.DllPath = beside;
            return;
        }
        if (VendorDllIdentity.Describe(_settings.DllPath).Length != 0)
        {
            _settings.DllPath = "";
        }
    }

    private void RefreshQuietStatus() => PaintPcStatus();

    private void PaintPcStatus()
    {
        string path = Path.Combine(_settings.EffectiveHome, "HWFrequence.txt");
        string? text = ReadFrequenceText();
        string freq;
        if (text == null)
        {
            freq = Loc.S("未找到 " + path, "Missing " + path);
        }
        else
        {
            HwFrequenceParse parsed = HwFrequence.Parse(text);
            string pair = parsed.SyntaxOk ? parsed.DesiredHz + "," + parsed.NativeHz : "—";
            string state = !parsed.SyntaxOk
                ? Loc.S("无法读取", "Unreadable")
                : parsed.CompatibleWith100Ms ? "100 ms" : Loc.S("不是 100 ms", "Not 100 ms");
            freq = path + "  ·  " + pair + "  ·  " + state;
        }
        string dll = string.IsNullOrWhiteSpace(_settings.DllPath)
            ? VendorDllIdentity.FixedPath(AppContext.BaseDirectory)
            : _settings.DllPath;
        bool ready = VendorDllIdentity.Describe(dll).Length == 0;
        string dllLine = ready
            ? Loc.S("HWSendData.dll 已就绪", "HWSendData.dll ready")
            : Loc.S("未找到 HWSendData.dll", "HWSendData.dll not found");
        CommStatus.Text = freq + "\n" + dllLine;
    }

    private static string BlockReason(PanelSettings settings, bool exists, string? text, string dll)
    {
        if (!exists || text == null)
        {
            return "未找到频率文件";
        }
        if (!HwFrequence.Parse(text).CompatibleWith100Ms)
        {
            return "频率不是 100 ms";
        }
        return "未找到 HWSendData.dll";
    }

    private string? ReadFrequenceText()
    {
        try
        {
            string path = Path.Combine(_settings.EffectiveHome, "HWFrequence.txt");
            return File.Exists(path) ? File.ReadAllText(path) : null;
        }
        catch (Exception)
        {
            return null;
        }
    }

    private void ShowOven(string zh, string? en = null)
    {
        _ovenZh = zh;
        _ovenEn = en ?? Loc.EnOf(zh);
        OvenText.Text = Loc.S(_ovenZh, _ovenEn);
    }

    private void ShowPid(string zh, string? en = null)
    {
        _pidZh = zh;
        _pidEn = en ?? Loc.EnOf(zh);
        PidStatus.Text = Loc.S(_pidZh, _pidEn);
    }

    private void ShowEvent(string zh, string? en = null)
    {
        _eventZh = zh;
        _eventEn = en ?? Loc.EnOf(zh);
        EventNote.Text = Loc.S(_eventZh, _eventEn);
    }

    private void ShowDet(string zh, string en)
    {
        _detZh = zh;
        _detEn = en;
        DetText.Text = Loc.S(zh, en);
    }

    private void ShowParam(string zh, string en)
    {
        _paramZh = zh;
        _paramEn = en;
        ParamStatus.Text = Loc.S(zh, en);
    }

    private void SaveParams_Click(object sender, RoutedEventArgs e)
    {
        string sampling = SamplingBox.Text.Trim();
        if (sampling.Length == 0)
        {
            ShowParam("采样时间不能为空", "Sampling time cannot be empty");
            return;
        }
        if (!double.TryParse(sampling, System.Globalization.NumberStyles.Float, System.Globalization.CultureInfo.InvariantCulture, out double seconds) || seconds < 0 || double.IsNaN(seconds))
        {
            ShowParam("采样时间须大于或等于 0", "Sampling time must be at least 0");
            return;
        }
        for (int i = 0; i < _channelBoxes.Length; i++)
        {
            if (_channelBoxes[i] == null || _channelBoxes[i].SelectedIndex < 0)
            {
                ShowParam("请为每个通道选择一个选项", "Select an option for every channel");
                return;
            }
        }
        _settings.SamplingTime = sampling;
        _settings.Channels = string.Join(",", SelectedChannelIds());
        _settings.ParamsSaved = true;
        RememberSettings();
        ApplyInstalled();
        ShowParam("配置已保存", "Settings saved");
    }

    private void BuildChannelRows()
    {
        string[] selected = SelectedChannelIds();
        ChannelRows.Children.Clear();
        string[] labels = Loc.Chinese
            ? new[] { "空 / （未接）", "进样口1", "进样口2", "检测器1", "检测器2", "检测器3", "检测器4", "柱箱", "尾箱", "备用" }
            : new[] { "Empty / (not installed)", "Inlet 1", "Inlet 2", "Detector 1", "Detector 2", "Detector 3", "Detector 4", "Oven", "Auxiliary oven", "Spare" };
        for (int i = 0; i < ChannelMap.Count; i++)
        {
            var row = new DockPanel { Margin = new Thickness(0, 2, 0, 2), LastChildFill = true };
            var name = new TextBlock
            {
                Text = Loc.S("通道" + (i + 1), "Ch" + (i + 1)),
                Width = 72,
                VerticalAlignment = VerticalAlignment.Center,
                FontSize = 13
            };
            DockPanel.SetDock(name, Dock.Left);
            var box = new ComboBox { Height = 32, Margin = new Thickness(8, 0, 0, 0), VerticalContentAlignment = VerticalAlignment.Center };
            foreach (string label in labels)
            {
                box.Items.Add(label);
            }
            int index = Array.IndexOf(ChannelMap.OptionIds, selected[i]);
            box.SelectedIndex = index < 0 ? 0 : index;
            _channelBoxes[i] = box;
            row.Children.Add(name);
            row.Children.Add(box);
            ChannelRows.Children.Add(row);
        }
    }

    private string[] SelectedChannelIds()
    {
        if (_channelBoxes[0] == null)
        {
            return ChannelMap.Normalize(_settings.Channels);
        }
        var ids = new string[ChannelMap.Count];
        for (int i = 0; i < ids.Length; i++)
        {
            int index = _channelBoxes[i].SelectedIndex;
            ids[i] = index >= 0 && index < ChannelMap.OptionIds.Length ? ChannelMap.OptionIds[index] : "none";
        }
        return ids;
    }

    private void ApplyInstalled()
    {
        string saved = _settings.Channels;
        SetPrimary(Inlet1Card, Inlet1Off, ChannelMap.Installed(saved, "inlet1"));
        SetPrimary(Det1Card, Det1Off, ChannelMap.Installed(saved, "detector1"));
        SetSecondary(Inlet2Card, Inlet2Title, Inlet2Mark, ChannelMap.Installed(saved, "inlet2"));
        SetSecondary(AuxCard, AuxTitle, AuxMark, ChannelMap.Installed(saved, "aux_oven"));
        SetSecondary(Det2Card, Det2Title, Det2Mark, ChannelMap.Installed(saved, "detector2"));
        SetSecondary(Det3Card, Det3Title, Det3Mark, ChannelMap.Installed(saved, "detector3"));
    }

    private static void SetPrimary(Border live, Border off, bool installed)
    {
        live.Visibility = installed ? Visibility.Visible : Visibility.Collapsed;
        off.Visibility = installed ? Visibility.Collapsed : Visibility.Visible;
    }

    private void SetSecondary(Border card, TextBlock title, TextBlock mark, bool installed)
    {
        card.Background = Freeze(installed ? "#FFFFFF" : "#E8ECF1");
        card.BorderBrush = Freeze(installed ? "#DAE1EA" : "#C6CED8");
        title.Foreground = Freeze(installed ? "#16243A" : "#9AA3B0");
        mark.Visibility = installed ? Visibility.Collapsed : Visibility.Visible;
    }

    private void ApplyFanVentWords()
    {
        FanCard.Text = _fanKey switch
        {
            "run" => Loc.S("运转", "Running"),
            "stop" => Loc.S("停止", "Stopped"),
            _ => Loc.S("未知", "Unknown")
        };
        VentCard.Text = _ventKey switch
        {
            "open" => Loc.S("开", "Open"),
            "closed" => Loc.S("关", "Closed"),
            _ => Loc.S("未知", "Unknown")
        };
    }

    private void ApplyLanguage(bool save)
    {
        Loc.Chinese = _chinese;
        if (save)
        {
            _settings.Chinese = _chinese;
            _settings.Save(SettingsPath());
        }
        NativeShell.SetTitle(Loc.S("气相色谱仪", "GC"));
        ShowPage(_page);
        Loc.Apply(this);
        PaintLangChips();
        RefreshMainActions();
        ShowWatch();
        PaintPcStatus();
        PaintEventChannels();
        PaintEventTable();
        ReloadEvents();
        ApplyFanVentWords();
        ShowStatusLine();
        OvenText.Text = Loc.S(_ovenZh, _ovenEn);
        PidStatus.Text = Loc.S(_pidZh, _pidEn);
        EventNote.Text = Loc.S(_eventZh, _eventEn);
        DetText.Text = Loc.S(_detZh, _detEn);
        BuildChannelRows();
        ApplyInstalled();
        ShowParam(_paramZh, _paramEn);
        if (_scanZh.Length != 0)
        {
            ShowScan(_scanZh, _scanEn);
        }
        if (PinError.Text.Length != 0)
        {
            PinError.Text = Loc.S("密码不正确", "Incorrect PIN");
        }
    }

    private void PaintLangChips()
    {
        LangZh.Foreground = _chinese ? Brushes.White : Freeze("#2A3542");
        LangZh.Background = _chinese ? Freeze("#3D638A") : Brushes.White;
        LangEn.Foreground = _chinese ? Freeze("#2A3542") : Brushes.White;
        LangEn.Background = _chinese ? Brushes.White : Freeze("#3D638A");
    }

    private bool OvenHasEntry()
    {
        if (OvenMax.Text.Trim().Length > 0 || OvenEquil.Text.Trim().Length > 0 || OvenStable.Text.Trim().Length > 0)
        {
            return true;
        }
        for (int i = 0; i < 8; i++)
        {
            if (OvenTemp(i).Length > 0 || OvenHold(i).Length > 0 || (i > 0 && OvenRate(i).Length > 0))
            {
                return true;
            }
        }
        return false;
    }

    private string OvenTemp(int index) => OvenTempBox(index).Text.Trim();
    private string OvenHold(int index) => OvenHoldBox(index).Text.Trim();
    private string OvenRate(int index) => index == 0 ? "0" : OvenRateBox(index).Text.Trim();
    private TextBox OvenTempBox(int index) => (TextBox)FindName("OvenT" + index)!;
    private TextBox OvenHoldBox(int index) => (TextBox)FindName("OvenH" + index)!;
    private TextBox OvenRateBox(int index) => (TextBox)FindName("OvenR" + index)!;

    private static string BlankZero(string text) => string.IsNullOrWhiteSpace(text) ? "0" : text.Trim();

    private static bool IsNumber(string text)
    {
        return double.TryParse(text.Trim(), System.Globalization.NumberStyles.Float, System.Globalization.CultureInfo.InvariantCulture, out _);
    }

    private bool TryFillOven(string json)
    {
        if (!json.Contains("maxTemperature", StringComparison.Ordinal))
        {
            return false;
        }
        OvenMax.Text = JsonFields.Show(json, "maxTemperature");
        OvenEquil.Text = JsonFields.Show(json, "equilibriumTime");
        OvenStable.Text = JsonFields.Show(json, "equilibriumStableSec");
        OvenLoop.IsChecked = JsonFields.TryToken(json, "loop", out string loop) && (loop == "1" || loop.Equals("true", StringComparison.OrdinalIgnoreCase));
        int cursor = 0;
        for (int i = 0; i < 8; i++)
        {
            int rateAt = json.IndexOf("\"rate\"", cursor, StringComparison.Ordinal);
            if (rateAt < 0)
            {
                return false;
            }
            if (i > 0)
            {
                OvenRateBox(i).Text = TokenAt(json, rateAt);
            }
            int tempAt = json.IndexOf("\"temperature\"", rateAt, StringComparison.Ordinal);
            int holdAt = tempAt < 0 ? -1 : json.IndexOf("\"holdTime\"", tempAt, StringComparison.Ordinal);
            if (tempAt < 0 || holdAt < 0)
            {
                return false;
            }
            OvenTempBox(i).Text = TokenAt(json, tempAt);
            OvenHoldBox(i).Text = TokenAt(json, holdAt);
            cursor = holdAt + 8;
        }
        return true;
    }

    private static string TokenAt(string json, int keyAt)
    {
        int colon = json.IndexOf(':', keyAt);
        if (colon < 0)
        {
            return "";
        }
        int i = colon + 1;
        while (i < json.Length && char.IsWhiteSpace(json[i]))
        {
            i++;
        }
        if (i < json.Length && json[i] == '"')
        {
            i++;
        }
        int start = i;
        while (i < json.Length && json[i] != '"' && json[i] != ',' && json[i] != '}')
        {
            i++;
        }
        return json[start..i].Trim();
    }

    private readonly List<(string On, string Off)>[] _eventSlots = Enumerable.Range(0, 6).Select(_ => new List<(string On, string Off)>()).ToArray();
    private readonly bool[] _eventLoop = new bool[6];
    private readonly string[] _eventPeriod = { "00:00", "00:00", "00:00", "00:00", "00:00", "00:00" };
    private int _eventChannel;
    private int _eventGroup = -1;
    private bool _eventEditing;

    private void BuildEventChannels()
    {
        EventChannels.Children.Clear();
        for (int i = 0; i < 6; i++)
        {
            var button = new Button
            {
                Content = Loc.S("事件" + (i + 1), "Event " + (i + 1)),
                Tag = i.ToString(System.Globalization.CultureInfo.InvariantCulture),
                Height = 36,
                Margin = new Thickness(2, 0, 2, 0),
                FontSize = 12
            };
            button.Click += EventChannel_Click;
            EventChannels.Children.Add(button);
        }
        PaintEventChannels();
    }

    private void EventChannel_Click(object sender, RoutedEventArgs e)
    {
        if (sender is Button button && int.TryParse(button.Tag as string, out int index))
        {
            _eventChannel = index;
            _eventGroup = -1;
            EventLoop.IsChecked = _eventLoop[index];
            EventPeriod.Text = _eventPeriod[index];
            PaintEventChannels();
            PaintEventTable();
        }
    }

    private void PaintEventChannels()
    {
        for (int i = 0; i < EventChannels.Children.Count; i++)
        {
            if (EventChannels.Children[i] is Button button)
            {
                bool on = i == _eventChannel;
                button.Content = Loc.S("事件" + (i + 1), "Event " + (i + 1));
                button.Foreground = on ? Brushes.White : Freeze("#16243A");
                button.Background = Freeze(on ? "#3D638A" : "#FFFFFF");
                button.BorderThickness = new Thickness(on ? 0 : 1);
            }
        }
    }

    private void PaintEventTable()
    {
        EventTable.Children.Clear();
        var slots = _eventSlots[_eventChannel];
        EventCount.Text = slots.Count + Loc.S(" / 8 组", " / 8 groups");
        for (int i = 0; i < 8; i++)
        {
            bool filled = i < slots.Count;
            bool selected = i == _eventGroup;
            var row = new Grid { Height = 36, Background = Freeze(selected ? "#E7EEF4" : i % 2 == 0 ? "#FFFFFF" : "#F9FBFD"), Tag = i.ToString(System.Globalization.CultureInfo.InvariantCulture) };
            row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(0.7, GridUnitType.Star) });
            row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1.2, GridUnitType.Star) });
            row.ColumnDefinitions.Add(new ColumnDefinition { Width = new GridLength(1.2, GridUnitType.Star) });
            row.MouseLeftButtonUp += EventRow_Click;
            AddEventCell(row, 0, (i + 1).ToString(System.Globalization.CultureInfo.InvariantCulture));
            AddEventCell(row, 1, filled ? slots[i].On : "");
            AddEventCell(row, 2, filled ? slots[i].Off : "");
            EventTable.Children.Add(row);
        }
    }

    private static void AddEventCell(Grid row, int column, string text)
    {
        var block = new TextBlock { Text = text, HorizontalAlignment = HorizontalAlignment.Center, VerticalAlignment = VerticalAlignment.Center, FontSize = 14 };
        Grid.SetColumn(block, column);
        row.Children.Add(block);
    }

    private void EventRow_Click(object sender, System.Windows.Input.MouseButtonEventArgs e)
    {
        if (sender is Grid row && int.TryParse(row.Tag as string, out int index) && index < _eventSlots[_eventChannel].Count)
        {
            _eventGroup = index;
            PaintEventTable();
        }
    }

    private void EventAdd_Click(object sender, RoutedEventArgs e)
    {
        if (_eventSlots[_eventChannel].Count >= 8)
        {
            ShowEvent("每路最多 8 组");
            return;
        }
        _eventEditing = false;
        EventEditorTitle.Text = "添加时间点";
        EventOn.Text = "";
        EventOff.Text = "";
        EventEditor.Visibility = Visibility.Visible;
    }

    private void EventEdit_Click(object sender, RoutedEventArgs e)
    {
        if (_eventGroup < 0 || _eventGroup >= _eventSlots[_eventChannel].Count)
        {
            ShowEvent("请先选择一组");
            return;
        }
        _eventEditing = true;
        EventEditorTitle.Text = "编辑时间点";
        EventOn.Text = _eventSlots[_eventChannel][_eventGroup].On;
        EventOff.Text = _eventSlots[_eventChannel][_eventGroup].Off;
        EventEditor.Visibility = Visibility.Visible;
    }

    private void EventDelete_Click(object sender, RoutedEventArgs e)
    {
        if (_eventGroup < 0 || _eventGroup >= _eventSlots[_eventChannel].Count)
        {
            ShowEvent("请先选择一组");
            return;
        }
        _eventSlots[_eventChannel].RemoveAt(_eventGroup);
        _eventGroup = -1;
        SaveTimeEvents();
        PaintEventTable();
        ShowEvent("时间点已删除");
    }

    private void EventTrigger_Click(object sender, RoutedEventArgs e)
    {
        ShowEvent("立即触发只记在本机，未下发仪器");
    }

    private void EventLoopApply_Click(object sender, RoutedEventArgs e)
    {
        _eventLoop[_eventChannel] = EventLoop.IsChecked == true;
        _eventPeriod[_eventChannel] = EventPeriod.Text.Trim();
        SaveTimeEvents();
        ShowEvent("循环设置已保存");
    }

    private void EventEditorCancel_Click(object sender, RoutedEventArgs e) => EventEditor.Visibility = Visibility.Collapsed;

    private void EventEditorOk_Click(object sender, RoutedEventArgs e)
    {
        string on = EventOn.Text.Trim();
        string off = EventOff.Text.Trim();
        if (on.Length == 0 || off.Length == 0)
        {
            ShowEvent("开启和关闭时间不能为空");
            return;
        }
        if (_eventEditing && _eventGroup >= 0 && _eventGroup < _eventSlots[_eventChannel].Count)
        {
            _eventSlots[_eventChannel][_eventGroup] = (on, off);
        }
        else
        {
            _eventSlots[_eventChannel].Add((on, off));
            _eventGroup = _eventSlots[_eventChannel].Count - 1;
        }
        EventEditor.Visibility = Visibility.Collapsed;
        SaveTimeEvents();
        PaintEventTable();
        ShowEvent("时间点已保存");
    }

    private string TimeEventPath() => Path.Combine(AppContext.BaseDirectory, "panel.timeevents");

    private void LoadTimeEvents()
    {
        if (!File.Exists(TimeEventPath()))
        {
            return;
        }
        foreach (string line in File.ReadAllLines(TimeEventPath()))
        {
            string[] part = line.Split('\t');
            if (part.Length < 2 || !int.TryParse(part[0], out int channel) || channel < 0 || channel > 5)
            {
                continue;
            }
            if (part[1] == "loop" && part.Length >= 4)
            {
                _eventLoop[channel] = part[2] == "1";
                _eventPeriod[channel] = part[3];
                continue;
            }
            if (part.Length >= 3 && _eventSlots[channel].Count < 8)
            {
                _eventSlots[channel].Add((part[1], part[2]));
            }
        }
        EventLoop.IsChecked = _eventLoop[0];
        EventPeriod.Text = _eventPeriod[0];
    }

    private void SaveTimeEvents()
    {
        var lines = new List<string>();
        for (int channel = 0; channel < 6; channel++)
        {
            foreach ((string on, string off) in _eventSlots[channel])
            {
                lines.Add(channel + "\t" + on.Replace('\t', ' ') + "\t" + off.Replace('\t', ' '));
            }
            lines.Add(channel + "\tloop\t" + (_eventLoop[channel] ? "1" : "0") + "\t" + _eventPeriod[channel].Replace('\t', ' '));
        }
        File.WriteAllLines(TimeEventPath(), lines);
    }

    private void ShowWatch()
    {
        TimeSpan elapsed = _watchFrom == null ? _watchDone : DateTime.UtcNow - _watchFrom.Value;
        string clock = elapsed.ToString(@"mm\:ss", System.Globalization.CultureInfo.InvariantCulture);
        ClockText.Text = clock;
        WatchStartButton.Content = Loc.S(_watch.IsEnabled ? "停止" : "启动", _watch.IsEnabled ? "Stop" : "Start");
        WatchStartButton.Background = Freeze(_watch.IsEnabled ? "#FF7018" : "#3D638A");
    }

    private async Task<string> SendLine(string verb, string? payload, bool quiet = false, CancellationToken token = default)
    {
        if (quiet && !_homePoll.MaySend(verb))
        {
            return "未发送";
        }
        if (_link == null)
        {
            if (!quiet)
            {
                Note("未连接，未发送 " + verb + "。");
            }
            return "未连接";
        }
        return await _link.ExchangeAsync(verb, payload, token);
    }

    private void Note(string text)
    {
        SetStatus(text);
    }
}
