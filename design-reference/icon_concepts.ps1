Add-Type -AssemblyName System.Drawing

$output = 'C:\Kromer\design-reference\icon_concepts.png'
$bitmap = [System.Drawing.Bitmap]::new(1400, 1080)
$g = [System.Drawing.Graphics]::FromImage($bitmap)
$g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
$g.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::AntiAliasGridFit

function ColorOf([string]$hex) { return [System.Drawing.ColorTranslator]::FromHtml($hex) }
function Fill([string]$hex) { return [System.Drawing.SolidBrush]::new((ColorOf $hex)) }
function Stroke([string]$hex, [float]$width) {
    $pen = [System.Drawing.Pen]::new((ColorOf $hex), $width)
    $pen.StartCap = [System.Drawing.Drawing2D.LineCap]::Round
    $pen.EndCap = [System.Drawing.Drawing2D.LineCap]::Round
    $pen.LineJoin = [System.Drawing.Drawing2D.LineJoin]::Round
    return $pen
}
function Rounded([float]$x,[float]$y,[float]$w,[float]$h,[float]$r) {
    $path = [System.Drawing.Drawing2D.GraphicsPath]::new()
    $d = $r * 2
    $path.AddArc($x,$y,$d,$d,180,90)
    $path.AddArc(($x+$w-$d),$y,$d,$d,270,90)
    $path.AddArc(($x+$w-$d),($y+$h-$d),$d,$d,0,90)
    $path.AddArc($x,($y+$h-$d),$d,$d,90,90)
    $path.CloseFigure()
    return $path
}
function DrawRound([float]$x,[float]$y,[float]$w,[float]$h,[float]$r,[string]$fill,[string]$border,[float]$line=1) {
    $path = Rounded $x $y $w $h $r
    if ($fill) { $g.FillPath((Fill $fill),$path) }
    if ($border) { $g.DrawPath((Stroke $border $line),$path) }
    $path.Dispose()
}
function TextAt([string]$value,[float]$x,[float]$y,[float]$w,[float]$h,[float]$size,[string]$color,[bool]$bold=$false) {
    $style = if ($bold) { [System.Drawing.FontStyle]::Bold } else { [System.Drawing.FontStyle]::Regular }
    $font = [System.Drawing.Font]::new('Segoe UI',$size,$style,[System.Drawing.GraphicsUnit]::Pixel)
    $format = [System.Drawing.StringFormat]::new()
    $format.Alignment = [System.Drawing.StringAlignment]::Center
    $format.LineAlignment = [System.Drawing.StringAlignment]::Center
    $g.DrawString($value,$font,(Fill $color),([System.Drawing.RectangleF]::new($x,$y,$w,$h)),$format)
    $font.Dispose();$format.Dispose()
}
function Icon([string]$kind,[float]$cx,[float]$cy,[string]$color,[float]$width=3.2) {
    $p = Stroke $color $width
    switch ($kind) {
        'home' {
            $points = [System.Drawing.PointF[]]@(
                [System.Drawing.PointF]::new($cx-17,$cy-2),
                [System.Drawing.PointF]::new($cx,$cy-16),
                [System.Drawing.PointF]::new($cx+17,$cy-2))
            $g.DrawLines($p,$points)
            $g.DrawLine($p,$cx-12,$cy-5,$cx-12,$cy+15)
            $g.DrawLine($p,$cx+12,$cy-5,$cx+12,$cy+15)
            $g.DrawLine($p,$cx-12,$cy+15,$cx+12,$cy+15)
            $g.DrawLine($p,$cx-3,$cy+15,$cx-3,$cy+4)
            $g.DrawLine($p,$cx+4,$cy+15,$cx+4,$cy+4)
            $g.DrawLine($p,$cx-3,$cy+4,$cx+4,$cy+4)
        }
        'receipt' {
            $points = [System.Drawing.PointF[]]@(
                [System.Drawing.PointF]::new($cx-13,$cy-16),
                [System.Drawing.PointF]::new($cx+13,$cy-16),
                [System.Drawing.PointF]::new($cx+13,$cy+17),
                [System.Drawing.PointF]::new($cx+7,$cy+13),
                [System.Drawing.PointF]::new($cx+1,$cy+17),
                [System.Drawing.PointF]::new($cx-5,$cy+13),
                [System.Drawing.PointF]::new($cx-13,$cy+17),
                [System.Drawing.PointF]::new($cx-13,$cy-16))
            $g.DrawLines($p,$points)
            $g.DrawLine($p,$cx-7,$cy-7,$cx+7,$cy-7)
            $g.DrawLine($p,$cx-7,$cy,$cx+7,$cy)
            $g.DrawLine($p,$cx-7,$cy+7,$cx+3,$cy+7)
        }
        'card' {
            DrawRound ($cx-19) ($cy-13) 38 27 5 '' $color $width
            $g.DrawLine($p,$cx-17,$cy-3,$cx+17,$cy-3)
            $g.DrawLine($p,$cx-11,$cy+7,$cx-2,$cy+7)
        }
        'tune' {
            foreach ($yy in @(-11,0,11)) { $g.DrawLine($p,$cx-18,$cy+$yy,$cx+18,$cy+$yy) }
            $background = if ($color -eq '#087A5A' -or $color -eq '#67736F') { '#F9FBFA' } else { '#1B1C20' }
            foreach ($item in @(@(7,-11),@(-7,0),@(5,11))) {
                $bx=$cx+$item[0];$by=$cy+$item[1]
                $g.FillEllipse((Fill $background),$bx-6,$by-6,12,12)
                $g.DrawEllipse($p,$bx-6,$by-6,12,12)
            }
        }
        'swap' {
            $g.DrawLine($p,$cx-16,$cy-8,$cx+13,$cy-8)
            $g.DrawLine($p,$cx+13,$cy-8,$cx+6,$cy-14)
            $g.DrawLine($p,$cx+13,$cy-8,$cx+6,$cy-2)
            $g.DrawLine($p,$cx+16,$cy+8,$cx-13,$cy+8)
            $g.DrawLine($p,$cx-13,$cy+8,$cx-6,$cy+2)
            $g.DrawLine($p,$cx-13,$cy+8,$cx-6,$cy+14)
        }
        'bank' {
            $points = [System.Drawing.PointF[]]@(
                [System.Drawing.PointF]::new($cx-18,$cy-8),
                [System.Drawing.PointF]::new($cx,$cy-18),
                [System.Drawing.PointF]::new($cx+18,$cy-8))
            $g.DrawLines($p,$points)
            $g.DrawLine($p,$cx-18,$cy-8,$cx+18,$cy-8)
            foreach ($xx in @(-12,0,12)) { $g.DrawLine($p,$cx+$xx,$cy-4,$cx+$xx,$cy+12) }
            $g.DrawLine($p,$cx-18,$cy+14,$cx+18,$cy+14)
        }
        'gear' {
            $g.DrawEllipse($p,$cx-10,$cy-10,20,20)
            $g.DrawEllipse($p,$cx-3,$cy-3,6,6)
            for($i=0;$i -lt 8;$i++) {
                $a=$i*[Math]::PI/4
                $g.DrawLine($p,($cx+[Math]::Cos($a)*12),($cy+[Math]::Sin($a)*12),($cx+[Math]::Cos($a)*17),($cy+[Math]::Sin($a)*17))
            }
        }
        'add' {
            $g.DrawLine($p,$cx-11,$cy,$cx+11,$cy)
            $g.DrawLine($p,$cx,$cy-11,$cx,$cy+11)
        }
    }
    $p.Dispose()
}
function Nav([float]$y,[bool]$light,[bool]$alternate) {
    $bg=if($light){'#F9FBFA'}else{'#1B1C20'}
    $border=if($light){'#DDE4E2'}else{'#777A80'}
    $muted=if($light){'#67736F'}else{'#A1A1AA'}
    $active=if($light){'#087A5A'}else{'#10B981'}
    DrawRound 205 $y 990 168 65 $bg $border 2
    $centers=@(310,505,700,895,1090)
    $icons=if($alternate){@('home','swap','add','bank','gear')}else{@('home','receipt','add','card','tune')}
    $labels=@('Inicio','Movimientos','','Deudas','Ajustes')
    if($alternate) { DrawRound 823 ($y+15) 144 138 46 $(if($light){'#E6F2EE'}else{'#263B35'}) '' }
    $glass=if($light){'#E6F2EE'}else{'#263B35'}
    DrawRound 648 ($y+23) 104 104 52 $glass $(if($light){'#FFFFFF'}else{'#81B5A4'}) 2
    for($i=0;$i -lt 5;$i++) {
        $iconColor=if($i -eq 2){if($light){'#075A45'}else{'#E2FFF2'}}elseif($i -eq 3){$active}else{$muted}
        $cy=if($i -eq 2){$y+75}else{$y+61}
        Icon $icons[$i] $centers[$i] $cy $iconColor $(if($i -eq 2){5}else{3.3})
        if($i -ne 2) { TextAt $labels[$i] ($centers[$i]-90) ($y+101) 180 43 24 $iconColor ($i -eq 3) }
    }
}

$g.Clear((ColorOf '#0F1114'))
TextAt 'Nuevos iconos para Kromer' 90 34 1220 70 46 '#F4F7F6' $true
TextAt 'Mismo trazo, lectura más clara y botón + integrado al vidrio' 90 109 1220 48 25 '#A8B5B0'

TextAt 'A  ·  Material Rounded  /  Oscuro' 205 190 990 48 29 '#F4F7F6' $true
Nav 247 $false $false
TextAt 'home   ·   receipt_long   ·   add   ·   credit_card   ·   tune' 205 430 990 40 22 '#9AA8A3'

TextAt 'A  ·  Material Rounded  /  Claro' 205 505 990 48 29 '#F4F7F6' $true
DrawRound 174 562 1052 220 42 '#F2F6F4' ''
Nav 588 $true $false

TextAt 'B  ·  Línea minimal con selección en cápsula' 205 814 990 48 29 '#F4F7F6' $true
Nav 870 $false $true
TextAt 'home   ·   swap_horiz   ·   add   ·   account_balance   ·   settings' 205 1041 990 35 21 '#9AA8A3'

$bitmap.Save($output,[System.Drawing.Imaging.ImageFormat]::Png)
$g.Dispose();$bitmap.Dispose()
Write-Output $output
