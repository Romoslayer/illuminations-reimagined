# Runs a command on a separate, invisible Windows desktop and waits for it. Windows opened there (the game, or any
# error pop-up a mod shows) never appear on the user's screen, never take focus and can't capture the mouse.
# Used to run production Minecraft clients for testing, at below-normal priority. Exit code: the command's, or 124
# after the timeout (killed).
param(
    [string]$CommandLine,
    [string]$CommandFile,
    [Parameter(Mandatory = $true)][string]$WorkingDirectory,
    [int]$TimeoutSeconds = 600,
    [string]$DesktopName = 'IlluminationsTest'
)
Add-Type @"
using System;
using System.ComponentModel;
using System.Runtime.InteropServices;
using System.Text;
public static class HiddenDesktop {
    [StructLayout(LayoutKind.Sequential, CharSet = CharSet.Unicode)]
    struct STARTUPINFO {
        public int cb; public string lpReserved; public string lpDesktop; public string lpTitle;
        public int dwX, dwY, dwXSize, dwYSize, dwXCountChars, dwYCountChars, dwFillAttribute, dwFlags;
        public short wShowWindow, cbReserved2; public IntPtr lpReserved2, hStdInput, hStdOutput, hStdError;
    }
    [StructLayout(LayoutKind.Sequential)]
    struct PROCESS_INFORMATION { public IntPtr hProcess, hThread; public int dwProcessId, dwThreadId; }
    [DllImport("user32.dll", SetLastError = true, CharSet = CharSet.Unicode)]
    static extern IntPtr CreateDesktopW(string name, IntPtr device, IntPtr devMode, int flags, uint access, IntPtr attributes);
    [DllImport("user32.dll", SetLastError = true)] static extern bool CloseDesktop(IntPtr desktop);
    [DllImport("kernel32.dll", SetLastError = true, CharSet = CharSet.Unicode)]
    static extern bool CreateProcessW(string app, StringBuilder commandLine, IntPtr pa, IntPtr ta, bool inherit,
        uint flags, IntPtr env, string cwd, ref STARTUPINFO si, out PROCESS_INFORMATION pi);
    [DllImport("kernel32.dll")] static extern uint WaitForSingleObject(IntPtr handle, uint ms);
    [DllImport("kernel32.dll")] static extern bool GetExitCodeProcess(IntPtr process, out uint code);
    [DllImport("kernel32.dll")] static extern bool TerminateProcess(IntPtr process, uint code);
    [DllImport("kernel32.dll")] static extern bool CloseHandle(IntPtr handle);

    public static int Run(string commandLine, string cwd, string desktopName, int timeoutSeconds, Action<string> log) {
        IntPtr desktop = CreateDesktopW(desktopName, IntPtr.Zero, IntPtr.Zero, 0, 0x10000000 /* GENERIC_ALL */, IntPtr.Zero);
        if (desktop == IntPtr.Zero) throw new Win32Exception(Marshal.GetLastWin32Error(), "CreateDesktop");
        try {
            STARTUPINFO si = new STARTUPINFO();
            si.cb = Marshal.SizeOf(typeof(STARTUPINFO));
            si.lpDesktop = desktopName;
            PROCESS_INFORMATION pi;
            if (!CreateProcessW(null, new StringBuilder(commandLine), IntPtr.Zero, IntPtr.Zero, false,
                    0x08000000 /* CREATE_NO_WINDOW */ | 0x00004000 /* BELOW_NORMAL_PRIORITY_CLASS */, IntPtr.Zero, cwd, ref si, out pi)) {
                throw new Win32Exception(Marshal.GetLastWin32Error(), "CreateProcess");
            }
            log("started pid " + pi.dwProcessId + " on hidden desktop '" + desktopName + "'");
            int code;
            if (WaitForSingleObject(pi.hProcess, (uint) timeoutSeconds * 1000) != 0) {
                TerminateProcess(pi.hProcess, 124);
                WaitForSingleObject(pi.hProcess, 10000);
                log("timed out after " + timeoutSeconds + " s; killed");
                code = 124;
            } else {
                uint exit;
                GetExitCodeProcess(pi.hProcess, out exit);
                code = (int) exit;
                log("exited with " + code);
            }
            CloseHandle(pi.hThread);
            CloseHandle(pi.hProcess);
            return code;
        } finally {
            CloseDesktop(desktop);
        }
    }
}
"@
if ($CommandFile) { $CommandLine = Get-Content -Raw $CommandFile }
$code = [HiddenDesktop]::Run($CommandLine.Trim(), $WorkingDirectory, $DesktopName, $TimeoutSeconds, [Action[string]] { param($m) [Console]::Out.WriteLine($m) })
exit $code
