# Renders docs/uml/svg/*.svg to PNG screenshots and prints docs/uml/document.html to PDF.
# Usage (from the project root):  powershell -File docs/uml/src/build-pdf.ps1 [-PngOnly]
param([switch]$PngOnly)
# Chrome logs progress to stderr, so do not treat stderr output as a failure.
$ErrorActionPreference = 'Continue'

$root   = Resolve-Path (Join-Path $PSScriptRoot '..\..\..')
$uml    = Join-Path $root 'docs\uml'
$svgDir = Join-Path $uml 'svg'
$pngDir = Join-Path $uml 'png'
$chrome = 'C:\Program Files\Google\Chrome\Application\chrome.exe'
if (-not (Test-Path $chrome)) { $chrome = 'C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe' }
$profile = Join-Path $env:TEMP 'nexora-uml-chrome'
New-Item -ItemType Directory -Force $pngDir | Out-Null

$sizes = Get-Content (Join-Path $svgDir 'sizes.json') -Raw | ConvertFrom-Json
foreach ($p in $sizes.PSObject.Properties) {
    $name = $p.Name; $w = $p.Value.width; $h = $p.Value.height
    $svg = (Join-Path $svgDir "$name.svg") -replace '\\', '/'
    $png = Join-Path $pngDir "$name.png"
    & $chrome --headless=new --disable-gpu --hide-scrollbars --user-data-dir="$profile" `
        --force-device-scale-factor=2 --window-size="$w,$h" --screenshot="$png" "file:///$svg" 2>$null | Out-Null
    Write-Output "PNG  $name ($w x $h)"
}

if (-not $PngOnly) {
    $html = (Join-Path $uml 'document.html') -replace '\\', '/'
    $pdf  = Join-Path (Join-Path $root 'docs') 'NEXORA-UML-Diagrams.pdf'
    & $chrome --headless=new --disable-gpu --user-data-dir="$profile" --no-pdf-header-footer `
        --print-to-pdf="$pdf" "file:///$html" 2>$null | Out-Null
    Write-Output "PDF  $pdf"
}
