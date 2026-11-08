$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing

$project = 'C:\Kromer'
$sourcePath = Join-Path $project 'design-reference\app-icon-source.jpg'
$source = [System.Drawing.Bitmap]::FromFile($sourcePath)
if ($source.Width -ne $source.Height) { throw 'El icono de origen debe ser cuadrado.' }

# Keep the original spacing around the symbol so Android's circular adaptive
# mask does not clip its strokes. The white outer corners are cleaned below.
$cropSize = $source.Width
$cropOffset = 0
$crop = [System.Drawing.Rectangle]::new($cropOffset, $cropOffset, $cropSize, $cropSize)

function Export-LauncherPng([string]$target, [int]$size) {
    $folder = Split-Path $target -Parent
    New-Item -ItemType Directory -Path $folder -Force | Out-Null
    $bitmap = [System.Drawing.Bitmap]::new($size, $size, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $graphics = [System.Drawing.Graphics]::FromImage($bitmap)
    $graphics.CompositingQuality = [System.Drawing.Drawing2D.CompositingQuality]::HighQuality
    $graphics.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $graphics.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $graphics.Clear([System.Drawing.ColorTranslator]::FromHtml('#101115'))
    $graphics.DrawImage($source, [System.Drawing.Rectangle]::new(0, 0, $size, $size), $crop, [System.Drawing.GraphicsUnit]::Pixel)
    $graphics.Dispose()
    $cornerExtent = [int]($size * 0.24)
    $dark = [System.Drawing.ColorTranslator]::FromHtml('#101115')
    foreach ($cornerX in @(0, ($size - $cornerExtent))) {
        foreach ($cornerY in @(0, ($size - $cornerExtent))) {
            for ($x = $cornerX; $x -lt $cornerX + $cornerExtent; $x++) {
                for ($y = $cornerY; $y -lt $cornerY + $cornerExtent; $y++) {
                    $pixel = $bitmap.GetPixel($x, $y)
                    if ($pixel.R -gt 45 -and $pixel.G -gt 45 -and $pixel.B -gt 45) {
                        $bitmap.SetPixel($x, $y, $dark)
                    }
                }
            }
        }
    }
    $bitmap.Save($target, [System.Drawing.Imaging.ImageFormat]::Png)
    $bitmap.Dispose()
}

Export-LauncherPng (Join-Path $project 'app\src\main\res\drawable-nodpi\ic_launcher_art.png') 1024
$sizes = [ordered]@{ mdpi=48; hdpi=72; xhdpi=96; xxhdpi=144; xxxhdpi=192 }
foreach ($density in $sizes.Keys) {
    $folder = Join-Path $project "app\src\main\res\mipmap-$density"
    $icon = Join-Path $folder 'ic_launcher.png'
    Export-LauncherPng $icon $sizes[$density]
    Copy-Item -LiteralPath $icon -Destination (Join-Path $folder 'ic_launcher_round.png') -Force
}

$source.Dispose()
Write-Output 'Launcher icons prepared.'
