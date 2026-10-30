param(
    [Parameter(Mandatory = $true)][string]$Source
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $MyInvocation.MyCommand.Path
$root = Split-Path -Parent $root
$res = Join-Path $root 'app\src\main\res'

Add-Type -AssemblyName System.Drawing

$image = [System.Drawing.Image]::FromFile($Source)

function New-RoundedPath([int]$size, [double]$radiusFactor) {
    $path = New-Object System.Drawing.Drawing2D.GraphicsPath
    $r = [math]::Round($size * $radiusFactor)
    $d = $r * 2
    $path.AddArc(0, 0, $d, $d, 180, 90)
    $path.AddArc($size - $d, 0, $d, $d, 270, 90)
    $path.AddArc($size - $d, $size - $d, $d, $d, 0, 90)
    $path.AddArc(0, $size - $d, $d, $d, 90, 90)
    $path.CloseFigure()
    return $path
}

function Save-Icon([int]$size, [string]$file, [bool]$rounded, [double]$scale) {
    $bitmap = New-Object System.Drawing.Bitmap($size, $size, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $graphics = [System.Drawing.Graphics]::FromImage($bitmap)
    $graphics.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
    $graphics.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $graphics.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $graphics.CompositingQuality = [System.Drawing.Drawing2D.CompositingQuality]::HighQuality
    $graphics.Clear([System.Drawing.Color]::Transparent)

    if ($rounded) {
        $clip = New-RoundedPath $size 0.22
        $graphics.SetClip($clip)
        $graphics.DrawImage($image, 0, 0, $size, $size)
        $clip.Dispose()
    } else {
        $inner = [int]($size * $scale)
        $offset = [int](($size - $inner) / 2)
        $graphics.DrawImage($image, $offset, $offset, $inner, $inner)
    }

    $graphics.Dispose()
    $bitmap.Save($file, [System.Drawing.Imaging.ImageFormat]::Png)
    $bitmap.Dispose()
}

$legacy = @{ 'mdpi' = 48; 'hdpi' = 72; 'xhdpi' = 96; 'xxhdpi' = 144; 'xxxhdpi' = 192 }
$adaptive = @{ 'mdpi' = 108; 'hdpi' = 162; 'xhdpi' = 216; 'xxhdpi' = 324; 'xxxhdpi' = 432 }

foreach ($density in $legacy.Keys) {
    $dir = Join-Path $res ("mipmap-" + $density)
    New-Item -ItemType Directory -Force -Path $dir | Out-Null
    Save-Icon $legacy[$density] (Join-Path $dir 'ic_launcher.png') $true 1.0
    Save-Icon $adaptive[$density] (Join-Path $dir 'ic_launcher_foreground.png') $false 0.62
}

$image.Dispose()
Write-Host 'Icons written.'
