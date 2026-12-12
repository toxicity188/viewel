# Run from the repository root after building resource-pack and starting the 26.4 fixture once.
$ErrorActionPreference = 'Stop'
$source = 'resource-pack/src/main/java/io/github/toxicity188/viewel/pack/RasterFont.java'
$work = 'verification/mctest/artifacts/costs'
$libraries = Get-ChildItem test-plugin/run/libraries/net/kyori,test-plugin/run/libraries/com/google/code/gson -Recurse -Filter '*.jar'
$classpath = 'resource-pack/build/libs/resource-pack-1.0.0.jar;' + ($libraries.FullName -join ';')
$dir = New-Item -ItemType Directory -Force "$work/reference"
$baseline = (git show "2a849b8:$source") -join "`n"
if ($LASTEXITCODE) { throw 'Missing baseline commit 2a849b8' }
$current = Get-Content -Raw $source
if (!$current.Contains('paint(raster, true)')) { throw 'Check the scan-order entry point' }
$ordered = $current.Replace('paint(raster, true)', 'paint(raster, false)')
[IO.File]::WriteAllText("$dir/BaselineRasterFont.java", $baseline.Replace('RasterFont', 'BaselineRasterFont'))
[IO.File]::WriteAllText("$dir/OrderedRasterFont.java", $ordered.Replace('RasterFont', 'OrderedRasterFont'))
javac -cp $classpath -d $dir "$dir/BaselineRasterFont.java" "$dir/OrderedRasterFont.java"
if ($LASTEXITCODE) { throw 'Cannot compile reference fonts' }
java -Xbatch -Xms512m -Xmx512m -cp "$dir;$classpath" verification/mctest/RasterCosts.java |
    Set-Content -Encoding ascii "$work/costs.csv"
if ($LASTEXITCODE) { throw 'Cost probe failed' }
