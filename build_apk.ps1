$ErrorActionPreference = 'Stop'

$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$node = (Get-Command node -ErrorAction Stop).Source
$script = Join-Path $root 'build_apk.js'

$process = Start-Process -FilePath $node -ArgumentList ('"' + $script + '"') -NoNewWindow -Wait -PassThru
if ($process.ExitCode -ne 0) { throw "Build failed with exit code $($process.ExitCode)" }
