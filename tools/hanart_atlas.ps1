# Downsample only the imported diffuse maps for the block atlas. Preserve source JARs.
param([switch]$FurnitureOnly)
$ErrorActionPreference='Stop'
Add-Type -AssemblyName System.Drawing
$dest=Join-Path $PSScriptRoot '../src/main/resources/assets/xianmen/textures/block/court'
New-Item -ItemType Directory -Path $dest -Force | Out-Null
Get-ChildItem (Join-Path $PSScriptRoot '../build/hanart/textures') -Filter '*.png' | ForEach-Object {
  if ($FurnitureOnly -and $_.BaseName -notmatch '^hanart_mod_(zhuyi|beikaomuyi|fangzhuo|yuanzhuo)$'){return}
  $source=[Drawing.Image]::FromFile($_.FullName)
  $limit=if($_.BaseName.StartsWith('dj_')){1024}else{512}
  $ratio=[Math]::Min(1.0,$limit/[Math]::Max($source.Width,$source.Height))
  $file=Join-Path $dest $_.Name
  try {
    if($ratio -eq 1){Copy-Item -LiteralPath $_.FullName -Destination $file -Force}
    else {
      $image=[Drawing.Bitmap]::new([int]($source.Width*$ratio),[int]($source.Height*$ratio))
      $g=[Drawing.Graphics]::FromImage($image)
      try {
        $g.InterpolationMode=[Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
        $g.DrawImage($source,0,0,$image.Width,$image.Height)
        $image.Save($file,[Drawing.Imaging.ImageFormat]::Png)
      } finally {$g.Dispose();$image.Dispose()}
    }
  } finally {$source.Dispose()}
}
Get-ChildItem $dest | Measure-Object Length -Sum