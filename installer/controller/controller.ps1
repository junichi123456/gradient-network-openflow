# コントローラーの入力を、闘技場（/arena）へ届ける。
#
# マイクラ本体はコントローラーを読まないため、遊ぶ人の PC でこれを動かしておく。
# controller.bat をダブルクリックすると動く。止めるときは窓を閉じる。
#
# 注意: UTF-8 (BOM 付き) で保存すること。中の C# は Windows PowerShell 5.1 が
# 読める書き方（C# 5）に限る。

param(
    # サーバーの場所。空なら前回の値か、この PC
    [string]$Server = "",
    # 闘技場の「画面・音・コントローラー」に出る6桁の番号。空なら前回の値か、尋ねる
    [string]$Code = ""
)

$ErrorActionPreference = "Stop"
$memo = Join-Path $PSScriptRoot "controller.txt"
$saved = @("", "")
if (Test-Path -LiteralPath $memo) { $saved = @([System.IO.File]::ReadAllLines($memo)) + @("", "") }

Write-Host "闘技場のコントローラー中継" -ForegroundColor Cyan
Write-Host "  準備しています…"

Add-Type -TypeDefinition @'
using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.Net;
using System.Net.Sockets;
using System.Runtime.InteropServices;
using System.Threading;

// ボタン番号は標準配置: 0A 1B 2X 3Y 4LB 5RB 6LT 7RT 8BACK 9START 10L3 11R3 12上 13下 14左 15右
public sealed class PadReading {
    public string Name = "";
    public int Buttons;
    public double X, Y, CX, CY;
}

// 読み方は元のゲーム（Fallen Arena）の Pad.cs と同じ。Xbox 系は XInput、それ以外は Windows 標準の機能で読む
public sealed class PadReader {
    [StructLayout(LayoutKind.Sequential)]
    struct XState { public uint Packet; public ushort Buttons; public byte LT, RT; public short LX, LY, RX, RY; }
    [StructLayout(LayoutKind.Sequential)]
    struct JoyInfo { public int Size, Flags, X, Y, Z, R, U, V, Buttons, Number, Pov, R1, R2; }
    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
    struct JoyCaps {
        public ushort Maker, Product;
        [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 32)] public string Name;
        public int X0, X1, Y0, Y1, Z0, Z1, Count, P0, P1, R0, R1, U0, U1, V0, V1, Caps, MaxAxes, Axes, MaxButtons;
        [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 32)] public string Key;
        [MarshalAs(UnmanagedType.ByValTStr, SizeConst = 260)] public string Oem;
    }
    delegate uint XGet(uint index, out XState state);
    [DllImport("xinput1_4.dll", EntryPoint = "XInputGetState")] static extern uint X14(uint index, out XState state);
    [DllImport("xinput9_1_0.dll", EntryPoint = "XInputGetState")] static extern uint X91(uint index, out XState state);
    [DllImport("winmm.dll")] static extern int joyGetPosEx(int id, ref JoyInfo info);
    [DllImport("winmm.dll", CharSet = CharSet.Unicode)] static extern int joyGetDevCapsW(IntPtr id, out JoyCaps caps, int size);

    static readonly int[] XMask = { 0x1000, 0x2000, 0x4000, 0x8000, 0x100, 0x200, 0, 0, 0x20, 0x10, 0x40, 0x80, 1, 2, 4, 8 };
    static readonly int[] PsOrder = { 2, 0, 1, 3 };
    readonly XGet get;
    readonly bool[] xOn = new bool[4];
    readonly bool[] joyOn = new bool[16];
    readonly JoyCaps[] caps = new JoyCaps[16];
    int scan;
    int chosen = -1; // 0-3 は XInput、100 からは標準の機能

    public PadReader() {
        XState s;
        try { X14(0, out s); get = X14; }
        catch (Exception) { try { X91(0, out s); get = X91; } catch (Exception) { get = null; } }
    }

    // つながっていない番号は2秒に1回だけ見る。毎回調べると重い
    void Scan() {
        bool any = false;
        for (int i = 0; i < 4 && get != null; i++) {
            XState s;
            xOn[i] = xOn[i] || get((uint)i, out s) == 0;
            any |= xOn[i];
        }
        // XInput で読めるものは標準の機能にも現れる。二重に読まないよう、どちらか一方だけを使う
        for (int i = 0; i < 16; i++) {
            joyOn[i] = false;
            if (any) continue;
            try {
                JoyInfo info = new JoyInfo();
                info.Size = 52; info.Flags = 255;
                joyOn[i] = joyGetDevCapsW((IntPtr)i, out caps[i], Marshal.SizeOf(typeof(JoyCaps))) == 0
                        && joyGetPosEx(i, ref info) == 0;
            } catch (Exception) { return; }
        }
    }

    // つながっているもののうち、最後にボタンを押したものを返す。無ければ null
    public PadReading Read() {
        if (scan-- <= 0) { scan = 120; Scan(); }
        PadReading kept = null;
        for (int i = 0; i < 4; i++) if (xOn[i]) kept = Choose(i, ReadX(i), kept);
        for (int i = 0; i < 16; i++) if (joyOn[i]) kept = Choose(100 + i, ReadJoy(i), kept);
        if (kept == null) chosen = -1;
        return kept;
    }

    PadReading Choose(int id, PadReading now, PadReading kept) {
        if (now == null) return kept;
        if (id == chosen) return now;
        if (chosen < 0 && now.Buttons != 0) { chosen = id; return now; }
        return kept;
    }

    public bool Seen {
        get { return Array.IndexOf(xOn, true) >= 0 || Array.IndexOf(joyOn, true) >= 0; }
    }

    PadReading ReadX(int i) {
        XState s;
        if (get((uint)i, out s) != 0) { xOn[i] = false; return null; }
        PadReading p = new PadReading();
        p.Name = "Xbox";
        for (int k = 0; k < 16; k++) if ((s.Buttons & XMask[k]) != 0) p.Buttons |= 1 << k;
        if (s.LT > 89) p.Buttons |= 1 << 6;
        if (s.RT > 89) p.Buttons |= 1 << 7;
        p.X = s.LX / 32767.0; p.Y = s.LY / 32767.0; p.CX = s.RX / 32767.0; p.CY = s.RY / 32767.0;
        return p;
    }

    static double Axis(int v, int a, int b) { return b > a ? (v - a) * 2.0 / (b - a) - 1 : 0; }

    PadReading ReadJoy(int i) {
        JoyInfo j = new JoyInfo();
        j.Size = 52; j.Flags = 255;
        if (joyGetPosEx(i, ref j) != 0) { joyOn[i] = false; return null; }
        JoyCaps c = caps[i];
        bool ps = c.Maker == 0x54C, nin = c.Maker == 0x57E;
        PadReading p = new PadReading();
        p.Name = ps ? "PlayStation" : nin ? "Nintendo" : "その他の";
        for (int k = 0; k < 12; k++) if ((j.Buttons >> (ps && k < 4 ? PsOrder[k] : k) & 1) != 0) p.Buttons |= 1 << k;
        p.X = Axis(j.X, c.X0, c.X1); p.Y = -Axis(j.Y, c.Y0, c.Y1);
        if (ps || nin) { p.CX = Axis(j.Z, c.Z0, c.Z1); p.CY = -Axis(j.R, c.R0, c.R1); }
        if (j.Pov >= 0 && j.Pov < 36000) {
            double a = j.Pov / 100.0 * Math.PI / 180, px = Math.Sin(a), py = Math.Cos(a);
            if (py > .4) p.Buttons |= 1 << 12;
            if (py < -.4) p.Buttons |= 1 << 13;
            if (px < -.4) p.Buttons |= 1 << 14;
            if (px > .4) p.Buttons |= 1 << 15;
        }
        return p;
    }
}

// 読んだものを1秒60回サーバーへ送る。届く形は PadServer.java に書いてある
public sealed class PadRelay {
    public const int Port = 25599;
    [DllImport("winmm.dll")] static extern int timeBeginPeriod(int ms);

    static byte Stick(double v) { return (byte)(sbyte)Math.Round(Math.Max(-1, Math.Min(1, v)) * 127); }

    public static byte[] Packet(int code, int seq, PadReading p) {
        byte[] b = new byte[18];
        b[0] = (byte)'F'; b[1] = (byte)'A'; b[2] = 1;
        for (int i = 0; i < 4; i++) { b[4 + i] = (byte)(code >> (24 - 8 * i)); b[8 + i] = (byte)(seq >> (24 - 8 * i)); }
        if (p != null) {
            b[12] = (byte)(p.Buttons >> 8); b[13] = (byte)p.Buttons;
            b[14] = Stick(p.X); b[15] = Stick(p.Y); b[16] = Stick(p.CX); b[17] = Stick(p.CY);
        }
        return b;
    }

    public static void Start(string host, int code) {
        PadReader reader = new PadReader();
        Run(host, code, reader.Read, delegate { return reader.Seen; },
                delegate(string line) { Console.WriteLine("  " + DateTime.Now.ToString("HH:mm:ss") + "  " + line); }, 0);
    }

    // seconds が 0 なら、止められるまで続ける
    public static void Run(string host, int code, Func<PadReading> read, Func<bool> seen, Action<string> show, double seconds) {
        try { timeBeginPeriod(1); } catch (Exception) { }
        IPAddress address = null;
        foreach (IPAddress a in Dns.GetHostAddresses(host)) if (a.AddressFamily == AddressFamily.InterNetwork) { address = a; break; }
        if (address == null) { show("サーバーの場所が見つかりません: " + host); return; }
        Socket socket = new Socket(AddressFamily.InterNetwork, SocketType.Dgram, ProtocolType.Udp);
        socket.Blocking = false;
        EndPoint to = new IPEndPoint(address, Port);
        byte[] back = new byte[16];
        Stopwatch clock = Stopwatch.StartNew();
        double heard = -9, next = 0;
        int answer = 0, seq = 0;
        string last = "";
        while (seconds <= 0 || clock.Elapsed.TotalSeconds < seconds) {
            PadReading p = read();
            try { socket.SendTo(Packet(code, ++seq, p), to); } catch (SocketException) { }
            try {
                while (socket.Available > 0) {
                    EndPoint from = new IPEndPoint(IPAddress.Any, 0);
                    int n = socket.ReceiveFrom(back, ref from);
                    if (n == 3 && back[0] == 'F' && back[1] == 'A') { answer = back[2]; heard = clock.Elapsed.TotalSeconds; }
                }
            } catch (SocketException) { }
            double now = clock.Elapsed.TotalSeconds;
            string pad = p != null ? p.Name + "コントローラー" : seen() ? "コントローラーのどれかのボタンを押してください" : "コントローラーが見つかりません";
            string line = now - heard < 2 ? answer == 1 ? "つながっています" : "番号が違うか、その人がまだ闘技場に入っていません" : "サーバーから返事がありません";
            line = line + "  /  " + pad;
            if (line != last && now > 1) { last = line; show(line); }
            next += 1 / 60.0;
            // 休止から戻ったときなどに、遅れを取り戻そうとして一気に送らない
            if (next < now - .1) next = now;
            if (next > now) Thread.Sleep(Math.Max(1, (int)((next - now) * 1000)));
        }
        socket.Close();
    }
}

public static class PadWindow {
    [DllImport("kernel32.dll")] static extern IntPtr GetStdHandle(int which);
    [DllImport("kernel32.dll")] static extern bool GetConsoleMode(IntPtr handle, out uint mode);
    [DllImport("kernel32.dll")] static extern bool SetConsoleMode(IntPtr handle, uint mode);

    public static void NoSelect() {
        try {
            IntPtr input = GetStdHandle(-10);
            uint mode;
            if (GetConsoleMode(input, out mode)) SetConsoleMode(input, (mode & ~0x40u) | 0x80u);
        } catch (Exception) { }
    }
}
'@

# 窓をクリックすると文字の選択になり、全体が止まって見える。選択をやめておく
[PadWindow]::NoSelect()

# 全角で打たれた数字や点も、そのまま使えるようにする
function Read-Answer([string]$usual) {
    $text = [string](Read-Host "  入力")
    $text = $text.Normalize([System.Text.NormalizationForm]::FormKC).Trim().Trim('[', ']').Trim()
    if ($text) { return $text }
    return $usual
}

# 数字だけのものは、Windows が IP アドレスと読んでしまう。6桁の番号の入れ間違いなので断る
function Test-Place([string]$name) {
    if (-not $name -or $name -match '^[0-9]+$') { return $false }
    try { return (@([System.Net.Dns]::GetHostAddresses($name)).Count -gt 0) } catch { return $false }
}

if ($saved[0] -match '^[0-9]{6}$' -and -not $saved[1]) { $saved[1] = $saved[0] }
$usual = if (Test-Place $saved[0]) { $saved[0] } else { "127.0.0.1" }
while (-not (Test-Place $Server)) {
    if ($Server) { Write-Host "  見つかりません: $Server" -ForegroundColor Yellow }
    Write-Host ""
    Write-Host "1/2 サーバーの場所" -ForegroundColor Cyan
    if ($usual -eq "127.0.0.1") {
        Write-Host "  サーバーがこの PC で動いているなら、何も打たずに Enter を押してください。"
    } else {
        Write-Host "  前回と同じ（$usual）なら、何も打たずに Enter を押してください。"
    }
    $Server = Read-Answer $usual
    # ここへ6桁の番号を入れた人は、場所はこのままでよい
    if ($Server -match '^[0-9]{6}$') {
        $Code = $Server
        $Server = $usual
        Write-Host "  6桁の番号として受け取りました: $Code" -ForegroundColor Green
    }
}
while ($Code -notmatch '^[0-9]{6}$') {
    Write-Host ""
    Write-Host "2/2 6桁の番号" -ForegroundColor Cyan
    Write-Host "  ゲーム内で /arena → Q → 画面・音・コントローラー を開くと、いちばん下に出ます。"
    if ($saved[1]) { Write-Host "  前回と同じ（$($saved[1])）なら、何も打たずに Enter を押してください。" }
    $Code = Read-Answer $saved[1]
    if ($Code -notmatch '^[0-9]{6}$') { Write-Host "  数字6桁で入れてください。" -ForegroundColor Yellow }
}
[System.IO.File]::WriteAllLines($memo, [string[]]@($Server, $Code))

Write-Host ""
Write-Host "動いています。この窓は開いたままにしてください。" -ForegroundColor Green
[PadRelay]::Start($Server, [int]$Code)
