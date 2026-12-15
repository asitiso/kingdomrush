# Export the original paintings into Android-ready assets without runtime atlas copies.
param([switch]$RitualsOnly)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$project = Split-Path $PSScriptRoot -Parent
$illustrations = Join-Path $project 'design/art-sources'
$assets = Join-Path $project 'assets'
function Export-Illustration {
    param([string]$Name,[string]$Target,[int]$Width,[int]$Height=0,[int[]]$Region)
    $source = [Drawing.Bitmap]::FromFile((Join-Path $illustrations "$Name.png"))
    if (!$Region) { $Region = @(0,0,$source.Width,$source.Height) }
    $part = [Drawing.Rectangle]::new($Region[0],$Region[1],$Region[2],$Region[3])
    if ($Height -le 0) { $Height = [Math]::Round($Width * $part.Height / $part.Width) }
    $tile = [Drawing.Bitmap]::new($Width,$Height,[Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $painter = [Drawing.Graphics]::FromImage($tile)
    try {
        $painter.CompositingMode = [Drawing.Drawing2D.CompositingMode]::SourceCopy
        $painter.InterpolationMode = [Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
        $painter.PixelOffsetMode = [Drawing.Drawing2D.PixelOffsetMode]::Half
        $painter.DrawImage($source,[Drawing.Rectangle]::new(0,0,$Width,$Height),$part,[Drawing.GraphicsUnit]::Pixel)
        $path = Join-Path $assets $Target
        if ($Target.EndsWith('.jpg')) {
            $encoder = [Drawing.Imaging.ImageCodecInfo]::GetImageEncoders() | Where-Object MimeType -EQ 'image/jpeg'
            $parameters = [Drawing.Imaging.EncoderParameters]::new(1)
            $parameters.Param[0] = [Drawing.Imaging.EncoderParameter]::new([Drawing.Imaging.Encoder]::Quality, [long]94)
            try { $tile.Save($path,$encoder,$parameters) } finally { $parameters.Dispose() }
        } else { $tile.Save($path,[Drawing.Imaging.ImageFormat]::Png) }
        Write-Host "$Target  ${Width}x$Height"
    } finally {
        $painter.Dispose()
        $tile.Dispose()
        $source.Dispose()
    }
}

foreach ($name in 'ember','breeze','lunar','briar','resonance') {
    foreach ($cell in 0..3) {
        $rect = @(($cell%2*627),([Math]::Floor($cell/2)*627),627,627)
        Export-Illustration $name "pieces/$name$($cell+1).png" 288 288 $rect
    }
}
if (!$RitualsOnly) {
Export-Illustration 'gatecrest' 'icon.png' 384 384
Export-Illustration 'campaign' 'campaign.jpg' 1536
Export-Illustration 'redstandard' 'ui/redstandard.jpg' 1922
Export-Illustration 'trainingyard' 'ui/trainingyard.jpg' 1050
Export-Illustration 'muster' 'pieces/muster.png' 400
Export-Illustration 'waysides' 'pieces/waysides.png' 640 480
Export-Illustration 'rallypoint' 'pieces/focus.png' 108
Export-Illustration 'promotion' 'pieces/promotion.png' 112 112 @(0,0,887,887)
Export-Illustration 'promotion' 'pieces/shortage.png' 112 112 @(887,0,887,887)
Export-Illustration 'triumph' 'ui/triumph.jpg' 1800
Export-Illustration 'lanterns' 'ui/lanterns.jpg' 1800
Export-Illustration 'homecoming' 'ui/homecoming.jpg' 1942
Export-Illustration 'springfair' 'ui/springfair.jpg' 1923
Export-Illustration 'harvest' 'ui/harvest.jpg' 1870
Export-Illustration 'starsrise' 'ui/starsrise.jpg' 1774
Export-Illustration 'guardians' 'ui/guardians.png' 312 312
# 4 fronts across x 3 roles. The HUD samples inside each 144px square.
Export-Illustration 'adversaries' 'ui/adversaries.jpg' 576 432
Export-Illustration 'ranks' 'ui/ranks.jpg' 576 432
Export-Illustration 'side_map' 'side_map.jpg' 1536
Export-Illustration 'wayposts' 'ui/posts.png' 630 624
Export-Illustration 'logo' 'ui/logo.png' 1100
Export-Illustration 'insignia' 'ui/insignia.png' 480 320
Export-Illustration 'inner_seal' 'ui/inner_seal.png' 160 160
Export-Illustration 'command_icons' 'ui/command_icons.png' 288 192
Export-Illustration 'officers' 'heroes/4.jpg' 600 600 @(0,0,886,886)
Export-Illustration 'officers' 'heroes/5.jpg' 600 600 @(888,0,886,886)
Export-Illustration 'officer_orders' 'ui/orders3.png' 384 384
Export-Illustration 'hawk_fx' 'pieces/hawk_fx.png' 768 512
Export-Illustration 'thunder' 'pieces/thunder1.png' 320 320 @(128,156,404,404)
Export-Illustration 'thunder' 'pieces/thunder2.png' 320 320 @(666,69,504,504)
Export-Illustration 'thunder' 'pieces/thunder3.png' 320 320 @(43,646,580,580)
Export-Illustration 'thunder' 'pieces/thunder4.png' 320 320 @(630,609,608,608)
$marks = @('gate','stores','wave','scout','zoom','pause','site_badge','warning','march')
foreach ($index in 0..8) {
    $box = @( ($index%3*418), ([Math]::Floor($index/3)*418), 418, 418 )
    $target = if ($index -eq 6) { 'pieces/site_badge.png' } else { "ui/marks/$($marks[$index]).png" }
    $side = if ($index -eq 6) { 120 } else { 72 }
    Export-Illustration 'field_marks' $target $side $side $box
}
foreach ($index in 0..3) {
    $box = @( ($index%2*627), ([Math]::Floor($index/2)*627), 627, 627 )
    Export-Illustration 'regional' "ui/marks/aid$index.png" 80 80 $box
}
Export-Illustration 'regional_fx' 'pieces/regional_fx.png' 512 512
# The far mountains and near foliage only need decoding on taller display shapes.
foreach ($i in 0..5) {
    Export-Illustration 'ridges' "pieces/ridge$i.jpg" 1248 201 @(3,(4+209*$i),1248,201)
}
$groveBounds = @( @(25,269), @(321,583), @(638,895), @(957,1209) )
foreach ($i in 0..3) {
    $span = $groveBounds[$i]
    Export-Illustration 'groves' "pieces/grove$i.png" 1056 0 @(7,$span[0],1240,($span[1]-$span[0]))
}
Export-Illustration 'walls' 'pieces/walls.png' 768 768
Export-Illustration 'orders' 'ui/orders.png' 384 384
Export-Illustration 'orders2' 'ui/orders2.png' 384 384
foreach ($index in 0..11) {
    $name = if ($index -lt 4) { 'guide_a' } elseif ($index -lt 8) { 'guide_b' } else { 'guide_c' }
    $left = 3+($index%2)*627
    $top = 3+[Math]::Floor(($index%4)/2)*627
    Export-Illustration $name "ui/lesson$index.jpg" 512 512 @($left,$top,621,621)
}
Export-Illustration 'heroes2' 'heroes/2.jpg' 600 600 @(0,0,886,886)
Export-Illustration 'heroes2' 'heroes/3.jpg' 600 600 @(888,0,886,886)
foreach ($hero in 0..1) {
    foreach ($pose in 0..2) {
        $name = if ($hero -eq 0) { "drummer$pose" } else { "frost$pose" }
        Export-Illustration 'stances' "pieces/$name.png" 320 320 @(($pose*512),($hero*512),512,512)
    }
}
Export-Illustration 'forts' 'ui/forts.png' 630 624
foreach ($i in 0..3) {
    $sheet = if ($i -lt 2) { 'recruits_first' } else { 'recruits_last' }
    Export-Illustration $sheet "ui/recruit$i.jpg" 1272 0 @(0,(2+512*($i%2)),1536,508)
}
Export-Illustration 'endings' 'ui/victory.jpg' 1152 0 @(0,0,1254,624)
Export-Illustration 'convoy_flags' 'ui/supplied.jpg' 1152 0 @(0,0,1254,624)
Export-Illustration 'convoy_flags' 'ui/cargo_lost.jpg' 1152 0 @(0,630,1254,624)
Export-Illustration 'watch_flags' 'ui/watch_won.jpg' 1152 0 @(0,0,1254,624)
Export-Illustration 'watch_flags' 'ui/watch_lost.jpg' 1152 0 @(0,630,1254,624)
Export-Illustration 'endings' 'ui/defeat.jpg' 1152 0 @(0,628,1254,626)
Export-Illustration 'effects' 'pieces/effects.png' 648 432
Export-Illustration 'guardian_summons' 'pieces/guardian_summons.png' 768 768
Export-Illustration 'talents' 'pieces/talents.png' 768 512
Export-Illustration 'roadside' 'pieces/roadside.png' 640 640
Export-Illustration 'trail_edges' 'pieces/trail_edges.png' 640 480
Export-Illustration 'paving' 'pieces/paving.png' 512 384
Export-Illustration 'plinths' 'pieces/plinths.png' 512 256
foreach ($index in 0..3) {
    $box = @( ($index%2*627), ([Math]::Floor($index/2)*627), 627, 627 )
    Export-Illustration 'night_posts' "pieces/stance$index.png" 320 320 $box
}
foreach ($index in 0..3) {
    Export-Illustration "pass$index" "terrain$($index+4).jpg" 1800 840
    Export-Illustration "fork$index" "terrain$($index+8).jpg" 1800 840
    Export-Illustration "ring$index" "terrain$($index+12).jpg" 1800 840
    Export-Illustration "convoy$index" "terrain$($index+16).jpg" 1800 840
    Export-Illustration "watch$index" "terrain$($index+20).jpg" 1800 840
    $box = @( (3+($index%2)*887), (3+[Math]::Floor($index/2)*444), 880, 436 )
    Export-Illustration 'showdown_views' "fronts/$($index+4).jpg" 864 432 $box
    Export-Illustration 'pincer_views' "fronts/$($index+8).jpg" 864 432 $box
    Export-Illustration 'ring_views' "fronts/$($index+12).jpg" 864 432 $box
    Export-Illustration 'convoy_views' "fronts/$($index+16).jpg" 864 432 $box
    Export-Illustration 'watch_views' "fronts/$($index+20).jpg" 864 432 $box
}

# Pack each gait without changing its relative scale. A narrow transparent gutter
# prevents neighbouring frames from showing through the GPU texture filter.
}
function Export-Motion {
    param([string]$Name,[int[]]$XStops,[int[]]$YStops,[double]$Scale)
    $rows = $YStops.Length-1
    $source = [Drawing.Bitmap]::FromFile((Join-Path $illustrations "$Name.png"))
    $cols = $XStops.Length-1
    $atlas = [Drawing.Bitmap]::new((192*$cols),(192*$rows),[Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $painter = [Drawing.Graphics]::FromImage($atlas)
    try {
        if ($source.Width -ne $XStops[-1] -or $source.Height -ne $YStops[-1]) { throw "Unexpected $Name dimensions" }
        $painter.InterpolationMode = [Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
        $painter.PixelOffsetMode = [Drawing.Drawing2D.PixelOffsetMode]::Half
        for ($row=0; $row -lt $rows; $row++) {
            $bounds = $XStops.Clone()
            if ($Name -eq 'stride2' -and $row -eq 1) { $bounds[1] = 374 }
            if ($Name -eq 'stride1' -and $row -eq 1) { $bounds[1] = 368 }
            if ($Name -eq 'escort' -and $row -eq 2) { $bounds[2] = 711; $bounds[3] = 1094 }
            if ($Name -eq 'landmarks' -and $row -eq 0) { $bounds[1] = 374 }
            for ($col=0; $col -lt $cols; $col++) {
                $x = $bounds[$col]
                $w = $bounds[$col+1]-$x
                $h = $YStops[$row+1]-$YStops[$row]
                $srcRect = [Drawing.Rectangle]::new($x,$YStops[$row],$w,$h)
                $tw = [int][Math]::Round($w*$Scale)
                $th = [int][Math]::Round($h*$Scale)
                if ($tw -gt 188 -or $th -gt 188) {throw "Missing gutter in $Name"}
                $dstRect = [Drawing.Rectangle]::new(192*$col+[Math]::Floor((192-$tw)/2),192*$row+[Math]::Floor((192-$th)/2),$tw,$th)
                $painter.DrawImage($source,$dstRect,$srcRect,[Drawing.GraphicsUnit]::Pixel)
            }
        }
        $atlas.Save((Join-Path $assets "pieces/$Name.png"),[Drawing.Imaging.ImageFormat]::Png)
        Write-Host "$Name  $cols x $rows  192px"
    } finally {
        $source.Dispose()
        $painter.Dispose()
        $atlas.Dispose()
    }
}
Export-Motion 'invocations' @(0,347,649,961,1279,1619) @(0,308,625,971) 0.50
Export-Illustration 'wardens' 'heroes/6.jpg' 600 600 @(0,0,886,886)
Export-Illustration 'wardens' 'heroes/7.jpg' 600 600 @(888,0,886,886)
Export-Illustration 'festivalorders' 'ui/orders4.png' 384 384
Export-Illustration 'dawnjoin' 'ui/recruit4.jpg' 1272 0 @(0,2,1536,508)
Export-Illustration 'dawnjoin' 'ui/recruit5.jpg' 1272 0 @(0,514,1536,508)
Export-Motion 'dawnrun' @(0,310,615,944,1254) @(0,310,627,942,1254) 0.57
Export-Motion 'petal_fx' @(0,444,880,1339,1774) @(0,442,887) 0.40
Export-Motion 'ritualmen' @(0,316,629,946,1261) @(0,319,616,933,1247) 0.57
Export-Motion 'forestfolk' @(0,321,626,935,1262) @(0,320,633,899,1246) 0.53
Export-Illustration 'fieldguide' 'ui/fieldguide.jpg' 896 448
Export-Illustration 'wildpaths' 'ui/wildpaths.jpg' 1254 1254
if ($RitualsOnly) { return }
foreach ($index in 0..3) {
    Export-Motion "stride$index" @(0,362,724,1086,1448) @(0,362,724,1086) 0.5
}
Export-Motion 'siege_lords' @(0,314,628,944,1254) @(0,310,606,905,1254) 0.53
Export-Motion 'windcolors' @(0,344,662,972,1278) @(0,313,617,917,1230) 0.49
Export-Motion 'volleys' @(0,362,724,1086,1448) @(0,362,704,1086) 0.36
Export-Motion 'grainpath' @(0,362,724,1086,1448) @(0,362,698,1086) 0.46
Export-Motion 'hillsides' @(0,362,724,1086,1448) @(0,359,724,1086) 0.49
Export-Motion 'moonbanks' @(0,362,724,1086,1448) @(0,350,704,1086) 0.49
Export-Illustration 'grainpath' 'ui/marks/cart.png' 96 96 @(0,0,362,362)
Export-Illustration 'grainpath' 'ui/marks/moon.png' 96 96 @(1086,724,362,362)
Export-Illustration 'grainpath' 'ui/marks/bale.png' 96 96 @(724,724,362,362)
Export-Motion 'captains' @(0,362,724,1086,1448) @(0,354,717,1086) 0.5
Export-Motion 'vanguard' @(0,362,724,1086,1448) @(0,310,549,825,1086) 0.51
Export-Motion 'escort' @(0,362,724,1086,1448) @(0,305,680,1086) 0.46
Export-Motion 'landmarks' @(0,364,712,1074,1448) @(0,398,728,1086) 0.47
Export-Motion 'heroes_run' @(0,320,629,945,1254) @(0,303,617,934,1254) 0.565
Export-Motion 'heroes_cast' @(0,314,633,942,1254) @(0,293,612,925,1254) 0.56
Export-Motion 'reinforcements' @(0,314,627,942,1254) @(0,314,627,942,1254) 0.57
$families = @('watchtower','stone_thrower','winch')
foreach ($index in 0..2) {
    foreach ($row in 0..1) {
        $piece = $families[$index] + '_' + ($row+2)
        Export-Illustration 'strongholds' "pieces/$piece.png" 320 320 @(($index*512),($row*512),512,512)
    }
    Export-Illustration 'camp' "pieces/camp$($index+1).png" 320 320 @(($index*724),0,724,724)
    Export-Illustration 'gates' "pieces/gate$index.png" 384 384 @(($index*724),0,724,724)
    Export-Illustration 'citadel' "pieces/citadel$index.png" 384 384 @(($index*724),0,724,724)
}
