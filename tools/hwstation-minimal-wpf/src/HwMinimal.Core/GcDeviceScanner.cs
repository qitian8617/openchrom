using System.Collections.Concurrent;
using System.Globalization;
using System.Net;
using System.Net.NetworkInformation;
using System.Net.Sockets;
using System.Text;

namespace HwMinimal;

public sealed class GcDeviceEndpoint
{
    public GcDeviceEndpoint(string host, int port)
    {
        if (string.IsNullOrWhiteSpace(host))
        {
            throw new ArgumentException("Host is empty.", nameof(host));
        }
        if (port is < 1 or > 65535)
        {
            throw new ArgumentOutOfRangeException(nameof(port));
        }
        Host = host.Trim();
        Port = port;
    }

    public string Host { get; }
    public int Port { get; }

    public string ToDisplayString() => Host + ": " + Port;

    public static bool TryParse(string? text, out GcDeviceEndpoint endpoint)
    {
        endpoint = null!;
        if (string.IsNullOrWhiteSpace(text))
        {
            return false;
        }
        int colon = text.LastIndexOf(':');
        if (colon <= 0)
        {
            return false;
        }
        string host = text[..colon].Trim();
        if (host.Length == 0 || host.Contains(' ', StringComparison.Ordinal))
        {
            return false;
        }
        if (!int.TryParse(text[(colon + 1)..].Trim(), NumberStyles.None, CultureInfo.InvariantCulture, out int port) || port is < 1 or > 65535)
        {
            return false;
        }
        endpoint = new GcDeviceEndpoint(host, port);
        return true;
    }
}

/// <summary>
/// Finds instruments that answer the non-PC hello. The probe is <see cref="GcCodec.Hello"/>,
/// never <see cref="GcCodec.HelloPc"/>, so a scan does not take the write lock.
/// </summary>
public sealed class GcDeviceScanner : IDisposable
{
    public const int DefaultPort = 8234;
    public const int ConnectTimeoutMs = 400;
    public const int HandshakeTimeoutMs = 1200;
    public const int OverallCapMs = 30_000;
    public static readonly int[] CommonPorts = { DefaultPort, 5024, 8000, 9000 };

    private readonly object _gate = new();
    private CancellationTokenSource? _scan;
    private int _scanning;
    private bool _disposed;

    public bool IsScanning => Volatile.Read(ref _scanning) == 1;

    public static int[] ResolvePorts(int preferredPort)
    {
        if (preferredPort is >= 1 and <= 65535)
        {
            return new[] { preferredPort };
        }
        return (int[])CommonPorts.Clone();
    }

    public static IReadOnlyList<string> PrefixesOrFallback(IEnumerable<string> detected)
    {
        string[] list = detected.Where(item => !string.IsNullOrWhiteSpace(item)).Distinct(StringComparer.Ordinal).ToArray();
        if (list.Length == 0)
        {
            return new[] { "192.168.1", "192.168.0", "10.0.0" };
        }
        return list;
    }

    public static IReadOnlyList<string> LocalSubnetPrefixes()
    {
        var found = new List<string>();
        try
        {
            foreach (NetworkInterface nic in NetworkInterface.GetAllNetworkInterfaces())
            {
                if (nic.OperationalStatus != OperationalStatus.Up || nic.NetworkInterfaceType == NetworkInterfaceType.Loopback)
                {
                    continue;
                }
                foreach (UnicastIPAddressInformation address in nic.GetIPProperties().UnicastAddresses)
                {
                    if (address.Address.AddressFamily != AddressFamily.InterNetwork || IPAddress.IsLoopback(address.Address))
                    {
                        continue;
                    }
                    byte[] octets = address.Address.GetAddressBytes();
                    found.Add(octets[0] + "." + octets[1] + "." + octets[2]);
                }
            }
        }
        catch (NetworkInformationException)
        {
        }
        return PrefixesOrFallback(found);
    }

    public void Cancel()
    {
        lock (_gate)
        {
            _scan?.Cancel();
        }
    }

    public void Dispose()
    {
        lock (_gate)
        {
            _disposed = true;
            _scan?.Cancel();
            Volatile.Write(ref _scanning, 0);
        }
    }

    /// <summary>
    /// Starts a scan. Returns null when a scan is already running or the scanner is disposed,
    /// so a second click is ignored and does not cancel the one in flight.
    /// Pass hosts to probe those addresses only. Null hosts walks local /24 prefixes.
    /// </summary>
    public Task<IReadOnlyList<GcDeviceEndpoint>>? TryScanAsync(int preferredPort, IReadOnlyList<string>? hosts = null, CancellationToken cancellationToken = default)
    {
        CancellationTokenSource linked;
        lock (_gate)
        {
            if (_disposed || Volatile.Read(ref _scanning) == 1)
            {
                return null;
            }
            _scan?.Dispose();
            _scan = CancellationTokenSource.CreateLinkedTokenSource(cancellationToken);
            linked = _scan;
            Volatile.Write(ref _scanning, 1);
        }
        return ScanCore(preferredPort, hosts, linked);
    }

    private async Task<IReadOnlyList<GcDeviceEndpoint>> ScanCore(int preferredPort, IReadOnlyList<string>? hosts, CancellationTokenSource linked)
    {
        try
        {
            using var timeout = CancellationTokenSource.CreateLinkedTokenSource(linked.Token);
            timeout.CancelAfter(OverallCapMs);
            List<GcDeviceEndpoint> found = await ProbeAll(Targets(preferredPort, hosts), timeout.Token).ConfigureAwait(false);
            linked.Token.ThrowIfCancellationRequested();
            return found;
        }
        finally
        {
            lock (_gate)
            {
                if (ReferenceEquals(_scan, linked))
                {
                    Volatile.Write(ref _scanning, 0);
                }
            }
        }
    }

    private static List<(string Host, int Port)> Targets(int preferredPort, IReadOnlyList<string>? hosts)
    {
        int[] ports = ResolvePorts(preferredPort);
        var targets = new List<(string, int)>();
        if (hosts != null)
        {
            foreach (string host in hosts)
            {
                if (string.IsNullOrWhiteSpace(host))
                {
                    continue;
                }
                foreach (int port in ports)
                {
                    targets.Add((host.Trim(), port));
                }
            }
            return targets;
        }
        foreach (string prefix in LocalSubnetPrefixes())
        {
            for (int host = 1; host <= 254; host++)
            {
                foreach (int port in ports)
                {
                    targets.Add((prefix + "." + host.ToString(CultureInfo.InvariantCulture), port));
                }
            }
        }
        return targets;
    }

    private static async Task<List<GcDeviceEndpoint>> ProbeAll(List<(string Host, int Port)> targets, CancellationToken token)
    {
        var found = new ConcurrentDictionary<string, GcDeviceEndpoint>(StringComparer.Ordinal);
        var tasks = new List<Task>(targets.Count);
        using var slots = new SemaphoreSlim(128);
        try
        {
            foreach ((string host, int port) in targets)
            {
                await slots.WaitAsync(token).ConfigureAwait(false);
                tasks.Add(ProbeOne(host, port, slots, found, token));
            }
        }
        catch (OperationCanceledException)
        {
        }
        try
        {
            await Task.WhenAll(tasks).ConfigureAwait(false);
        }
        catch (OperationCanceledException)
        {
        }
        return found.Values
            .OrderBy(item => item.Host, StringComparer.Ordinal)
            .ThenBy(item => item.Port)
            .ToList();
    }

    private static async Task ProbeOne(string host, int port, SemaphoreSlim slots, ConcurrentDictionary<string, GcDeviceEndpoint> found, CancellationToken token)
    {
        try
        {
            if (await ProbeAsync(host, port, token).ConfigureAwait(false))
            {
                var endpoint = new GcDeviceEndpoint(host, port);
                found.TryAdd(endpoint.ToDisplayString(), endpoint);
            }
        }
        finally
        {
            slots.Release();
        }
    }

    private static async Task<bool> ProbeAsync(string host, int port, CancellationToken token)
    {
        using var client = new TcpClient { NoDelay = true };
        using var connect = CancellationTokenSource.CreateLinkedTokenSource(token);
        connect.CancelAfter(ConnectTimeoutMs);
        try
        {
            await client.ConnectAsync(host, port, connect.Token).ConfigureAwait(false);
            await using NetworkStream stream = client.GetStream();
            using var read = CancellationTokenSource.CreateLinkedTokenSource(token);
            read.CancelAfter(HandshakeTimeoutMs);
            await stream.WriteAsync(GcCodec.Hello, read.Token).ConfigureAwait(false);
            byte[] buffer = new byte[256];
            int got = 0;
            while (got < buffer.Length)
            {
                int n = await stream.ReadAsync(buffer.AsMemory(got), read.Token).ConfigureAwait(false);
                if (n == 0)
                {
                    break;
                }
                got += n;
                string text = Encoding.ASCII.GetString(buffer, 0, got);
                if (text.Contains("HELLO_OK", StringComparison.OrdinalIgnoreCase))
                {
                    return true;
                }
                if (text.Contains('\n', StringComparison.Ordinal))
                {
                    return false;
                }
            }
            return false;
        }
        catch (Exception)
        {
            return false;
        }
    }
}
