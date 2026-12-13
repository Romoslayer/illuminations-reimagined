# Keeps this project's Minecraft dev client in the background: never the active window (so it can't capture the
# mouse), moved off-screen and to the bottom of the window stack, but not minimised, so it still renders frames.
# Only touches java processes whose command line matches -Match (default: this project's folder; not Gradle itself).
param([int]$Minutes = 6, [int]$Width = 1296, [int]$Height = 759, [string]$Match = 'Illuminations Reimagined')
Add-Type @"
using System;
using System.Runtime.InteropServices;
public static class W {
    [StructLayout(LayoutKind.Sequential)] public struct POINT { public int X, Y; }
    [StructLayout(LayoutKind.Sequential)] public struct RECT { public int Left, Top, Right, Bottom; }
    [StructLayout(LayoutKind.Sequential)] public struct WINDOWPLACEMENT {
        public int length, flags, showCmd; public POINT ptMinPosition, ptMaxPosition; public RECT rcNormalPosition; }
    [DllImport("user32.dll")] public static extern bool ShowWindow(IntPtr h, int cmd);
    [DllImport("user32.dll")] public static extern IntPtr GetForegroundWindow();
    [DllImport("user32.dll")] public static extern bool IsIconic(IntPtr h);
    [DllImport("user32.dll")] public static extern bool GetWindowRect(IntPtr h, out RECT r);
    [DllImport("user32.dll")] public static extern bool SetWindowPos(IntPtr h, IntPtr after, int x, int y, int cx, int cy, uint flags);
    [DllImport("user32.dll")] public static extern bool SetWindowPlacement(IntPtr h, ref WINDOWPLACEMENT p);
}
"@
$HWND_BOTTOM = [IntPtr]1
$SWP_NOSIZE = 0x1; $SWP_NOACTIVATE = 0x10
$OFF_X = -20000; $OFF_Y = -20000
function Hide-Offscreen([IntPtr]$h) {
    # Move off-screen and to the back of the window stack, keeping its size, without activating it.
    [W]::SetWindowPos($h, $HWND_BOTTOM, $OFF_X, $OFF_Y, 0, 0, $SWP_NOSIZE -bor $SWP_NOACTIVATE) | Out-Null
}
$deadline = (Get-Date).AddMinutes($Minutes)
$seen = @{}
$lowered = @{}
while ((Get-Date) -lt $deadline) {
    $procs = Get-CimInstance Win32_Process -Filter "Name='java.exe' OR Name='javaw.exe'" | Where-Object {
        $_.CommandLine -match $Match -and
        $_.CommandLine -notmatch 'GradleDaemon|GradleWrapperMain|gradle-wrapper|GradleWorkerMain'
    }
    foreach ($p in $procs) {
        $proc = Get-Process -Id $p.ProcessId -ErrorAction SilentlyContinue
        if (-not $proc) { continue }
        if (-not $lowered.ContainsKey($p.ProcessId)) {
            # Test games run below normal priority, so they never slow down whatever else the user is doing.
            try { $proc.PriorityClass = 'BelowNormal' } catch {}
            $lowered[$p.ProcessId] = $true
        }
        # Read once: the process can exit between two reads, which leaves the handle empty.
        $h = $proc.MainWindowHandle
        if (-not $h -or $h -eq [IntPtr]::Zero) { continue }
        if ([W]::GetForegroundWindow() -eq $h) {
            # Should not happen with SDL_WINDOW_ACTIVATE_WHEN_SHOWN=0. Minimise once so activation goes back to the
            # previous window, and leave it minimised (restoring it could make it active again).
            if (-not [W]::IsIconic($h)) {
                [W]::ShowWindow($h, 7) | Out-Null
                "$(Get-Date -Format HH:mm:ss.fff) pid $($p.ProcessId) WAS ACTIVE; minimised"
            }
            continue
        }
        $r = New-Object W+RECT; [W]::GetWindowRect($h, [ref]$r) | Out-Null
        if ((-not [W]::IsIconic($h)) -and $r.Left -gt -10000) {
            Hide-Offscreen $h
            if (-not $seen.ContainsKey($p.ProcessId)) {
                $seen[$p.ProcessId] = $true
                "$(Get-Date -Format HH:mm:ss.fff) pid $($p.ProcessId) '$($proc.MainWindowTitle)' moved off-screen, inactive"
            }
        }
    }
    Start-Sleep -Milliseconds 100
}
"watcher finished"
