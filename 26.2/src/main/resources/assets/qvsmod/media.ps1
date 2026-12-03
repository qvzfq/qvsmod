# qvsmod "now playing" bridge.
# Reads what Windows knows about the media that's playing (the same info the
# volume / media-key popup shows) and prints one JSON line per update.
# No Spotify account, token or Premium needed. Started and stopped by qvsmod.
param([string]$ArtBase)

[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$mgr = $null

# What happens with the album cover goes to media.log next to this script (for fixing problems).
$LogFile = Join-Path $PSScriptRoot 'media.log'
$lastLog = ''
function Log([string]$msg) {
    if ($msg -eq $script:lastLog) { return }
    $script:lastLog = $msg
    try { Add-Content -LiteralPath $LogFile -Value ("[" + (Get-Date -Format 'HH:mm:ss') + "] " + $msg) -Encoding UTF8 } catch { }
}
try { Set-Content -LiteralPath $LogFile -Value ("qvsmod media log, PowerShell " + $PSVersionTable.PSVersion + ", cover path: '" + $ArtBase + "'") -Encoding UTF8 } catch { }
try {
    Add-Type -AssemblyName System.Runtime.WindowsRuntime
    Add-Type -AssemblyName System.Drawing
    $asTaskGeneric = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {
        $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1'
    })[0]
    function Await($op, [Type]$type) {
        $task = $asTaskGeneric.MakeGenericMethod($type).Invoke($null, @($op))
        $null = $task.Wait(-1)
        return $task.Result
    }
    [void][Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]
    [void][Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType = WindowsRuntime]
    [void][Windows.Storage.Streams.DataReader, Windows.Storage.Streams, ContentType = WindowsRuntime]
    $mgr = Await ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])
} catch {
    Log ("Windows media info not available: " + $_.Exception.Message)
    [Console]::Out.WriteLine('{"error":"Windows media info is not available, using the Spotify window title instead"}')
    [Console]::Out.Flush()
}

# Commands from qvsmod (next / prev / toggle / play / pause) arrive as lines in media.cmd next to this script.
$CmdFile = Join-Path $PSScriptRoot 'media.cmd'
$wsh = $null
function Get-Session {
    if ($null -eq $script:mgr) { return $null }
    foreach ($x in $script:mgr.GetSessions()) { if ($x.SourceAppUserModelId -like '*Spotify*') { return $x } }
    return $script:mgr.GetCurrentSession()
}
function Do-Commands {
    if (-not (Test-Path -LiteralPath $CmdFile)) { return $false }
    $lines = @()
    try { $lines = Get-Content -LiteralPath $CmdFile -ErrorAction Stop; Remove-Item -LiteralPath $CmdFile -Force -ErrorAction SilentlyContinue } catch { return $false }
    $s = $null
    try { $s = Get-Session } catch { }
    foreach ($c in $lines) {
        $c = "$c".Trim()
        if (-not $c) { continue }
        try {
            if ($null -ne $s) {
                switch ($c) {
                    'next'   { $null = Await ($s.TrySkipNextAsync()) ([bool]) }
                    'prev'   { $null = Await ($s.TrySkipPreviousAsync()) ([bool]) }
                    'toggle' { $null = Await ($s.TryTogglePlayPauseAsync()) ([bool]) }
                    'play'   { $null = Await ($s.TryPlayAsync()) ([bool]) }
                    'pause'  { $null = Await ($s.TryPauseAsync()) ([bool]) }
                }
            } else {
                # no Windows media info: press the media keys instead
                if ($null -eq $script:wsh) { $script:wsh = New-Object -ComObject WScript.Shell }
                switch ($c) {
                    'next'   { $script:wsh.SendKeys([string][char]176) }
                    'prev'   { $script:wsh.SendKeys([string][char]177) }
                    default  { $script:wsh.SendKeys([string][char]179) }
                }
            }
            Log ("command: " + $c)
        } catch { Log ("command " + $c + " failed: " + $_.Exception.Message) }
    }
    return $true
}

$lastKey = ''
$artId = 0
$artKey = ''      # the song we already have a cover for
$artTries = 0     # attempts for the current song
$artErr = ''
$lastHash = ''    # cover of the previous song (Spotify can send the old cover for a moment)
$md5 = [System.Security.Cryptography.MD5]::Create()

# Reads the cover picture bytes from Windows. Two ways, because one fails on some PCs.
function Get-CoverBytes($thumb) {
    $rs = Await ($thumb.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType])
    try {
        $size = [uint32]$rs.Size
        if ($size -eq 0) { throw 'empty cover' }
        $reader = [Windows.Storage.Streams.DataReader]::new($rs.GetInputStreamAt(0))
        $null = Await ($reader.LoadAsync($size)) ([uint32])
        $bytes = New-Object byte[] $size
        $reader.ReadBytes($bytes)
        return ,$bytes
    } catch {
        $ns = [System.IO.WindowsRuntimeStreamExtensions]::AsStreamForRead($rs)
        $ms = New-Object System.IO.MemoryStream
        $ns.CopyTo($ms)
        $ns.Dispose()
        return ,$ms.ToArray()
    }
}
while ($true) {
    try {
        $info = $null
        if ($null -ne $mgr) {
            $s = $null
            foreach ($x in $mgr.GetSessions()) { if ($x.SourceAppUserModelId -like '*Spotify*') { $s = $x; break } }
            if ($null -eq $s) { $s = $mgr.GetCurrentSession() }
            if ($null -ne $s) {
                $p = Await ($s.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])
                $tl = $s.GetTimelineProperties()
                $pb = $s.GetPlaybackInfo()
                $key = "$($p.Title)|$($p.Artist)"
                if ($key -ne $lastKey) {
                    $lastKey = $key
                    $artTries = 0
                    $artErr = ''
                }
                # Try for the cover a few times: Spotify often gives Windows the picture a moment after the song changes.
                if ($ArtBase -and $artKey -ne $key -and $artTries -lt 25) {
                    $artTries++
                    if ($null -eq $p.Thumbnail) {
                        $artErr = 'no cover from Windows yet'
                        Log ("no cover from Windows for " + $key)
                    } else {
                        try {
                            $bytes = Get-CoverBytes $p.Thumbnail
                            $hash = [BitConverter]::ToString($md5.ComputeHash($bytes))
                            if ($hash -eq $lastHash -and $artTries -lt 6) {
                                $artErr = 'waiting for the new cover'
                            } else {
                                $ms = New-Object System.IO.MemoryStream(,$bytes)
                                $img = [System.Drawing.Image]::FromStream($ms)
                                $bmp = New-Object System.Drawing.Bitmap 64, 64
                                $gr = [System.Drawing.Graphics]::FromImage($bmp)
                                $gr.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
                                # crop to a centered square (Spotify covers are square; some apps aren't)
                                $side = [Math]::Min($img.Width, $img.Height)
                                $src = New-Object System.Drawing.Rectangle ([int](($img.Width - $side) / 2)), ([int](($img.Height - $side) / 2)), $side, $side
                                $gr.DrawImage($img, (New-Object System.Drawing.Rectangle 0, 0, 64, 64), $src, [System.Drawing.GraphicsUnit]::Pixel)
                                $gr.Dispose(); $img.Dispose(); $ms.Dispose()
                                $next = $artId + 1
                                $tmp = "$ArtBase.$next.tmp"
                                $bmp.Save($tmp, [System.Drawing.Imaging.ImageFormat]::Png)
                                $bmp.Dispose()
                                Move-Item -LiteralPath $tmp -Destination "$ArtBase.$next.png" -Force
                                $artId = $next
                                $artKey = $key
                                $lastHash = $hash
                                $artErr = ''
                                Log ("saved cover " + $artId + " for " + $key)
                            }
                        } catch {
                            $artErr = "$($_.Exception.Message)"
                            Log ("cover failed for " + $key + ": " + $artErr)
                        }
                    }
                }
                $info = @{
                    title   = $p.Title
                    artist  = $p.Artist
                    album   = $p.AlbumTitle
                    app     = $s.SourceAppUserModelId
                    pos     = [long]$tl.Position.TotalMilliseconds
                    dur     = [long]$tl.EndTime.TotalMilliseconds
                    upd     = $tl.LastUpdatedTime.ToUnixTimeMilliseconds()
                    playing = ($pb.PlaybackStatus.ToString() -eq 'Playing')
                    art     = $artId
                    arterr  = $artErr
                }
            }
        }
        if ($null -eq $info) {
            # Fallback: Spotify's window title is "Artist - Song" while playing.
            $sp = Get-Process -Name Spotify -ErrorAction SilentlyContinue |
                Where-Object { $_.MainWindowTitle -and $_.MainWindowTitle -notlike 'Spotify*' } | Select-Object -First 1
            if ($sp) {
                $parts = $sp.MainWindowTitle -split ' - ', 2
                $info = @{ title = $parts[-1]; artist = $parts[0]; app = 'Spotify'; playing = $true; pos = -1; dur = -1; upd = 0; art = 0 }
            }
        }
        if ($null -eq $info) { $info = @{ none = $true } }
        [Console]::Out.WriteLine(($info | ConvertTo-Json -Compress))
        [Console]::Out.Flush()
    } catch {
        [Console]::Out.WriteLine('{"error":"read failed"}')
        [Console]::Out.Flush()
    }
    # wait ~700 ms, but react to a command within 100 ms (and then report the change right away)
    for ($i = 0; $i -lt 7; $i++) {
        if (Do-Commands) { Start-Sleep -Milliseconds 250; break }
        Start-Sleep -Milliseconds 100
    }
}
