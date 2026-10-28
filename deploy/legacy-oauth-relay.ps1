# Reenvía el callback de Google (localhost:<puerto aleatorio>) al proceso
# que espera dentro del contenedor. El binario no acepta ese puerto desde Windows.
# Uso, con el compose ya en marcha (desde este directorio):
#   powershell -File .\legacy-oauth-relay.ps1
#   powershell -File .\legacy-oauth-relay.ps1 -ComposeFile compose.legacy.restart.yml

param(
    [string]$ComposeFile = "compose.legacy.yml"
)

$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot

function Invoke-Docker {
    $prev = $ErrorActionPreference
    $ErrorActionPreference = "Continue"
    try {
        $output = & docker @args 2>&1 | ForEach-Object { "$_" }
        return ($output -join "`n")
    } finally {
        $ErrorActionPreference = $prev
    }
}

function Get-LegacyContainerId {
    $id = (Invoke-Docker compose -f $ComposeFile ps -q legacy-weather).Trim()
    if (-not $id) {
        throw "No hay contenedor legacy-weather. Levantá $ComposeFile primero."
    }
    return ($id -split "\s+")[0]
}

function Get-ContainerLogs([string]$containerId) {
    $logs = Invoke-Docker logs $containerId
    $esc = [char]27
    $logs = [regex]::Replace($logs, "$esc\[[0-9;?]*[A-Za-z]", "")
    $logs = [regex]::Replace($logs, "$esc\][^\a]*(?:\a|\\)", "")
    return $logs
}

function Get-CallbackPort([string]$logs) {
    $found = [regex]::Matches($logs, 'redirect_uri=http(?:%3A%2F%2F|://)localhost(?:%3A|:)(\d{2,5})')
    if ($found.Count -eq 0) {
        $found = [regex]::Matches($logs, 'localhost(?:%3A|:)(\d{2,5})')
    }
    if ($found.Count -eq 0) {
        return $null
    }
    return [int]$found[$found.Count - 1].Groups[1].Value
}

Add-Type -TypeDefinition @"
using System;
using System.Diagnostics;
using System.IO;
using System.Net;
using System.Net.Sockets;
using System.Threading;

public static class LegacyOAuthRelay {
    public static void Run(int port, string containerId) {
        TcpListener listener = new TcpListener(IPAddress.Loopback, port);
        listener.Start();
        Console.WriteLine("RELAY_READY port=" + port);
        while (true) {
            TcpClient client = listener.AcceptTcpClient();
            string id = containerId;
            int callbackPort = port;
            ThreadPool.QueueUserWorkItem(delegate { Handle(client, id, callbackPort); });
        }
    }

    static void Handle(TcpClient client, string containerId, int port) {
        Console.WriteLine("BROWSER_CONNECTED");
        ProcessStartInfo psi = new ProcessStartInfo();
        psi.FileName = "docker";
        psi.Arguments = "run --rm -i --network container:" + containerId + " --entrypoint socat alpine/socat - TCP:127.0.0.1:" + port;
        psi.UseShellExecute = false;
        psi.RedirectStandardInput = true;
        psi.RedirectStandardOutput = true;
        psi.RedirectStandardError = true;
        psi.CreateNoWindow = true;
        Process proc = Process.Start(psi);
        Thread err = new Thread(new ThreadStart(delegate { try { proc.StandardError.ReadToEnd(); } catch (Exception) {} }));
        err.IsBackground = true;
        err.Start();
        Stream browser = client.GetStream();
        Stream stdin = proc.StandardInput.BaseStream;
        Stream stdout = proc.StandardOutput.BaseStream;
        Thread toDocker = new Thread(new ThreadStart(delegate { Pump(browser, stdin); }));
        Thread toBrowser = new Thread(new ThreadStart(delegate { Pump(stdout, browser); }));
        toDocker.IsBackground = true;
        toBrowser.IsBackground = true;
        toDocker.Start();
        toBrowser.Start();
        toDocker.Join();
        toBrowser.Join();
        try { client.Close(); } catch (Exception) {}
        try { if (!proc.HasExited) proc.Kill(); } catch (Exception) {}
        Console.WriteLine("BROWSER_DONE");
    }

    static void Pump(Stream from, Stream to) {
        byte[] buf = new byte[8192];
        try {
            int n;
            while ((n = from.Read(buf, 0, buf.Length)) > 0) {
                to.Write(buf, 0, n);
                to.Flush();
            }
        } catch (Exception) {
        }
        try { to.Flush(); } catch (Exception) {}
    }
}
"@

Write-Output "Esperando el puerto de callback en los logs..."
$containerId = $null
$port = $null
$logs = $null
for ($i = 0; $i -lt 90 -and -not $port; $i++) {
    try {
        $containerId = Get-LegacyContainerId
        $logs = Get-ContainerLogs $containerId
        if ($logs -match 'session restored') {
            Write-Output "SESSION_RESTORED"
            exit 0
        }
        $port = Get-CallbackPort $logs
    } catch {
        Write-Output ("relay-error: " + $_.Exception.Message)
        $containerId = $null
    }
    if (-not $port) {
        Start-Sleep -Seconds 1
    }
}
if (-not $port) {
    throw "No apareció el puerto de callback."
}

Write-Output "Bajando alpine/socat para el reenvío..."
Invoke-Docker pull alpine/socat | Out-Null

$authUrl = [regex]::Match($logs, 'https://accounts\.google\.com/o/oauth2/auth\?[^\s]+').Value
if ($authUrl) {
    Write-Output "OPEN_THIS $authUrl"
}
Write-Output "Abrí ese link. El navegador va a volver a http://localhost:${port}/ y este proceso lo entrega al contenedor."

[LegacyOAuthRelay]::Run($port, $containerId)
